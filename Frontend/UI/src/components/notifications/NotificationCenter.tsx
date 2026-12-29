import { useEffect, useRef, useState } from "react";
import { Bell, X } from "lucide-react";
import type { UserNotification } from "@harnness/sdk-vite-jsx";
import { Button } from "@/components/ui/button";
import { harnness } from "@/logic/harnness";

function decode(event: UserNotification) {
  let { message, options } = event;
  for (let depth = 0; depth < 3; depth++) {
    try {
      const value = JSON.parse(message);
      if (typeof value === "string") message = value;
      else if (typeof value?.message === "string") {
        message = value.message;
        if (!options?.length && Array.isArray(value.options)) options = value.options;
      } else break;
    } catch {
      break;
    }
  }

  const actions = (options?.length ? options : ["Allow", "Deny"]).map((option) => {
    const { label, url, solution } = typeof option === "string" ? { label: option } : option;
    // Only send solutions to the signed-in user's notification endpoint.
    const fromUrl = url && new URLSearchParams(url.split("?")[1]).get("solution");
    const fallback = /^(not allow|deny)$/i.test(label) ? "deny" : label.toLowerCase();
    return { label, solution: fromUrl || solution || fallback };
  });
  return { ...event, message, actions };
}

function NotificationItem({ item, userId, remove }: {
  item: ReturnType<typeof decode>;
  userId: number;
  remove: () => void;
}) {
  const [pending, setPending] = useState(false);
  const [failed, setFailed] = useState(false);

  async function respond(solution: string) {
    setPending(true);
    setFailed(false);
    try {
      await harnness.users.solveNotification(userId, item.notificationId, solution);
      remove();
    } catch {
      setFailed(true);
      setPending(false);
    }
  }

  return (
    <li className="grid min-w-0 gap-3 border-t border-border p-4">
      <div className="flex items-start gap-3">
        <p className="min-w-0 flex-1 whitespace-pre-wrap break-words">
          {item.progress && item.progressPercent != null && <strong>{item.progressPercent}% </strong>}
          {item.message}
        </p>
        {item.progress && <Button variant="ghost" size="icon-sm" aria-label="Dismiss progress" onClick={remove}><X /></Button>}
      </div>
      {item.progress ? (
        <progress className="h-1.5 w-full accent-primary" max={100} value={item.progressPercent} aria-label="Progress" />
      ) : (
        <div className="flex flex-wrap gap-2">
          {item.actions.map(({ label, solution }) => (
            <Button key={label} size="sm" variant={solution === "deny" ? "outline" : "default"}
              disabled={pending} onClick={() => void respond(solution)}>{label}</Button>
          ))}
        </div>
      )}
      {failed && <p role="alert" className="text-destructive">Could not send your response. Please try again.</p>}
    </li>
  );
}

export default function NotificationCenter({ userId }: { userId: number }) {
  const [items, setItems] = useState<ReturnType<typeof decode>[]>([]);
  const [open, setOpen] = useState(false);
  const [disconnected, setDisconnected] = useState(false);
  const center = useRef<HTMLDivElement>(null);
  const bell = useRef<HTMLButtonElement>(null);
  const timer = useRef<number | undefined>(undefined);
  const previousCount = useRef(0);

  useEffect(() => {
    let retry: number | undefined;
    let unsubscribe: () => void;
    function connect() {
      unsubscribe = harnness.users.subscribeToNotifications(userId, {
        onMessage(event) {
          setDisconnected(false);
          if (!Number.isSafeInteger(event?.notificationId)) return;
          const item = decode(event);
          setItems((current) => {
            const index = current.findIndex((entry) => entry.notificationId === item.notificationId);
            if (index === -1) return [item, ...current];
            if (!item.progress) return current;
            return current.map((entry, i) => i === index ? item : entry);
          });
        },
        onError() {
          setDisconnected(true);
          unsubscribe();
          retry = window.setTimeout(connect, 5000);
        },
      });
    }
    connect();
    return () => {
      window.clearTimeout(retry);
      window.clearTimeout(timer.current);
      unsubscribe();
    };
  }, [userId]);

  useEffect(() => {
    if (items.length > previousCount.current) {
      window.clearTimeout(timer.current);
      setOpen(true);
    }
    previousCount.current = items.length;
  }, [items.length]);

  useEffect(() => {
    if (!open) return;
    function outside(event: PointerEvent) {
      if (!center.current?.contains(event.target as Node)) setOpen(false);
    }
    function escape(event: KeyboardEvent) {
      if (event.key !== "Escape") return;
      if (center.current?.contains(document.activeElement)) bell.current?.focus();
      setOpen(false);
    }
    document.addEventListener("pointerdown", outside);
    document.addEventListener("keydown", escape);
    return () => {
      document.removeEventListener("pointerdown", outside);
      document.removeEventListener("keydown", escape);
    };
  }, [open]);

  return (
    <div ref={center} className="fixed right-4 top-2 z-40 text-sm md:top-4"
      onPointerEnter={(event) => {
        window.clearTimeout(timer.current);
        if (event.pointerType === "mouse") setOpen(true);
      }}
      onMouseLeave={() => { timer.current = window.setTimeout(() => setOpen(false), 1000); }}>
      <Button ref={bell} variant="outline" size="icon-lg" aria-label={`Notifications (${items.length})`}
        aria-expanded={open} className="relative rounded-full bg-popover shadow-sm"
        onClick={() => setOpen(true)}>
        <Bell />
        {items.length > 0 && <span className="absolute -right-1 -top-1 min-w-4 rounded-full bg-primary px-1 text-[10px] text-primary-foreground">{items.length}</span>}
      </Button>
        <section aria-label="Notifications" aria-hidden={!open}
          className={`absolute right-0 top-full mt-2 flex max-h-[min(560px,calc(100dvh-5rem))] w-[min(420px,calc(100vw-2rem))] origin-top-right flex-col overflow-hidden rounded-2xl border border-border bg-popover text-popover-foreground shadow-xl motion-safe:will-change-[opacity,transform] motion-safe:transition-[opacity,transform] motion-safe:duration-250 motion-safe:ease-[cubic-bezier(0.22,1,0.36,1)] motion-reduce:transition-none ${open ? "pointer-events-auto translate-y-0 scale-100 opacity-100" : "pointer-events-none -translate-y-1 scale-[0.98] opacity-0"}`}>
          <header className="flex items-center justify-between px-4 py-2">
            <h2 className="font-semibold">Notifications ({items.length})</h2>
            <Button variant="ghost" size="icon-sm" aria-label="Close notifications" onClick={() => setOpen(false)}><X /></Button>
          </header>
          {disconnected && <p role="status" className="px-4 pb-2 text-muted-foreground">Connection interrupted. Retrying...</p>}
          <ul aria-live="polite" className="overflow-y-auto overscroll-contain">
            {items.length === 0 && <li className="p-4 text-muted-foreground">No notifications yet.</li>}
            {items.map((item) => (
              <NotificationItem key={item.notificationId} item={item} userId={userId}
                remove={() => setItems((current) => current.filter((entry) => entry.notificationId !== item.notificationId))} />
            ))}
          </ul>
        </section>
    </div>
  );
}
