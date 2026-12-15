import { useEffect, useRef, useState } from "react";
import { LuBell, LuCheck, LuX } from "react-icons/lu";

const readableMessage = (value) => {
  let current = value;
  for (
    let attempt = 0;
    attempt < 3 && typeof current === "string";
    attempt += 1
  ) {
    try {
      const parsed = JSON.parse(current);
      if (typeof parsed === "string") {
        current = parsed;
      } else if (parsed?.message) {
        current = parsed.message;
      } else {
        break;
      }
    } catch {
      break;
    }
  }
  return typeof current === "string" ? current : String(current ?? "");
};

export default function NotificationCenter({
  api,
  userId,
  notifications,
  onSolved,
}) {
  const [open, setOpen] = useState(false);
  const [solving, setSolving] = useState(null);
  const [error, setError] = useState("");
  const notificationCountRef = useRef(notifications.length);
  const closeTimerRef = useRef(null);
  const centerRef = useRef(null);

  useEffect(() => {
    if (notifications.length > notificationCountRef.current) setOpen(true);
    notificationCountRef.current = notifications.length;
  }, [notifications.length]);

  const keepOpen = () => {
    if (closeTimerRef.current) window.clearTimeout(closeTimerRef.current);
    setOpen(true);
  };

  const scheduleClose = () => {
    if (closeTimerRef.current) window.clearTimeout(closeTimerRef.current);
    closeTimerRef.current = window.setTimeout(() => setOpen(false), 1000);
  };

  useEffect(() => {
    if (!open) return undefined;
    const closeOnEscape = (event) => event.key === "Escape" && setOpen(false);
    const closeOnOutsideClick = (event) => {
      if (!centerRef.current?.contains(event.target)) {
        if (closeTimerRef.current) window.clearTimeout(closeTimerRef.current);
        setOpen(false);
      }
    };
    document.addEventListener("keydown", closeOnEscape);
    document.addEventListener("pointerdown", closeOnOutsideClick);
    return () => {
      document.removeEventListener("keydown", closeOnEscape);
      document.removeEventListener("pointerdown", closeOnOutsideClick);
    };
  }, [open]);

  useEffect(
    () => () => {
      if (closeTimerRef.current) window.clearTimeout(closeTimerRef.current);
    },
    [],
  );

  const runOption = async (notification, option) => {
    if (!option?.url) return;
    setError("");
    setSolving(notification.notificationId);
    try {
      await api.client.request(option.url, { method: option.method || "POST" });
      onSolved?.(notification.notificationId);
    } catch (solveError) {
      setError(solveError.message || "Unable to complete notification action.");
    } finally {
      setSolving(null);
    }
  };

  const solve = async (notificationId, solution) => {
    setSolving(notificationId);
    try {
      await api.users.solveNotification(userId, notificationId, solution);
      onSolved?.(notificationId);
    } catch (solveError) {
      setError(solveError.message || "Unable to solve notification.");
    } finally {
      setSolving(null);
    }
  };

  return (
    <div
      ref={centerRef}
      className={`notification-center notification-center-floating ${open ? "notification-center-open" : ""}`}
      onMouseEnter={keepOpen}
      onMouseLeave={scheduleClose}
    >
      <button
        type="button"
        aria-label={`Notifications${notifications.length ? ` (${notifications.length})` : ""}`}
        aria-expanded={open}
        title="Notifications"
        className="icon-button notification-button"
        onClick={() => {
          if (closeTimerRef.current) window.clearTimeout(closeTimerRef.current);
          setOpen((current) => !current);
        }}
      >
        <LuBell aria-hidden="true" />
        {notifications.length > 0 && (
          <span className="notification-count">{notifications.length}</span>
        )}
      </button>
      {open && (
        <div className="notification-panel notification-panel-floating modal-surface">
            <div className="notification-panel-header">
              <span className="section-label">Notifications</span>
              <span className="chat-count">{notifications.length}</span>
            </div>
            {error && <p className="notification-error">{error}</p>}
            {notifications.length === 0 ? (
              <p className="empty-state">No notifications yet.</p>
            ) : (
              <div className="notification-list">
                {notifications.map((notification) => (
                  <div
                    className="notification-item"
                    key={`${notification.notificationId}-${notification.receivedAt}`}
                  >
                    <p>{readableMessage(notification.message)}</p>
                    <div className="notification-actions">
                      {notification.options?.length ? (
                        notification.options.map((option) => (
                          <button
                            key={option.label}
                            type="button"
                            disabled={solving === notification.notificationId}
                            onClick={() => runOption(notification, option)}
                          >
                            {option.label}
                          </button>
                        ))
                      ) : (
                        <>
                          <button
                            type="button"
                            disabled={solving === notification.notificationId}
                            onClick={() =>
                              solve(notification.notificationId, "allow")
                            }
                          >
                            <LuCheck aria-hidden="true" /> Allow
                          </button>
                          <button
                            type="button"
                            disabled={solving === notification.notificationId}
                            onClick={() =>
                              solve(notification.notificationId, "deny")
                            }
                          >
                            <LuX aria-hidden="true" /> Deny
                          </button>
                        </>
                      )}
                    </div>
                  </div>
                ))}
              </div>
            )}
        </div>
      )}
    </div>
  );
}
