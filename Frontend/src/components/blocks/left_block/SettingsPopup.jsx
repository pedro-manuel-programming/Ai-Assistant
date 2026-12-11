import { useEffect, useState } from "react";
import { LuMoon, LuSettings, LuSun, LuX } from "react-icons/lu";

export default function SettingsPopup({ email, userId, theme, onThemeChange, onClose }) {
  const [panel, setPanel] = useState(null);
  useEffect(() => {
    const closeOnEscape = event => event.key === "Escape" && onClose();
    document.addEventListener("keydown", closeOnEscape);
    return () => document.removeEventListener("keydown", closeOnEscape);
  }, [onClose]);

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-[var(--color-overlay)] p-4" onMouseDown={event => event.target === event.currentTarget && onClose()}>
      <section className="wave-popup grid w-full max-w-md gap-5 rounded-2xl border border-[var(--color-border)] bg-[var(--color-surface)] p-5 shadow-2xl" onMouseDown={event => event.stopPropagation()}>
        <header className="flex items-center justify-between">
          <div className="flex items-center gap-2">
            <LuSettings className="h-5 w-5 text-[var(--color-accent)]" aria-hidden="true" />
            <h2 className="text-lg font-semibold text-[var(--color-text)]">Settings</h2>
          </div>
          <button type="button" onClick={onClose} aria-label="Close settings" className="grid h-8 w-8 place-items-center rounded-lg text-[var(--color-text-muted)] hover:bg-[var(--color-surface-hover)] hover:text-[var(--color-text)]">
            <LuX className="h-4 w-4" aria-hidden="true" />
          </button>
        </header>
        {panel && <nav className="flex items-center gap-1 text-xs" aria-label="Settings path">
          <button type="button" onClick={() => setPanel(null)} className="text-[var(--color-accent)] hover:underline">Settings</button>
          <span className="text-[var(--color-text-muted)]">/</span>
          <span className="text-[var(--color-text-muted)]">{panel === "ui" ? "UI" : "User Data"}</span>
        </nav>}
        {!panel && <div className="grid gap-2">
          <button type="button" onClick={() => setPanel("user")} className="rounded-xl border border-[var(--color-border)] bg-[var(--color-surface-elevated)] p-3 text-left transition-colors hover:bg-[var(--color-surface-hover)]">
            <p className="text-sm font-medium text-[var(--color-text)]">User Data</p>
            <p className="mt-1 truncate text-xs text-[var(--color-text-muted)]">{email}</p>
          </button>
          <button type="button" onClick={() => setPanel("ui")} className="rounded-xl border border-[var(--color-border)] bg-[var(--color-surface-elevated)] p-3 text-left transition-colors hover:bg-[var(--color-surface-hover)]">
            <p className="text-sm font-medium text-[var(--color-text)]">UI</p>
            <p className="mt-1 text-xs text-[var(--color-text-muted)]">Appearance and theme</p>
          </button>
        </div>}
        {panel === "user" && <div className="grid gap-3 rounded-xl border border-[var(--color-border)] bg-[var(--color-surface-elevated)] p-3">
          <p className="text-xs uppercase tracking-wider text-[var(--color-text-muted)]">User Data</p>
          <div><p className="text-xs text-[var(--color-text-muted)]">Email</p><p className="truncate text-sm text-[var(--color-text)]">{email}</p></div>
          <div><p className="text-xs text-[var(--color-text-muted)]">User ID</p><p className="text-sm text-[var(--color-text)]">{userId}</p></div>
        </div>}
        {panel === "ui" && <div className="grid gap-3 rounded-xl border border-[var(--color-border)] bg-[var(--color-surface-elevated)] p-3">
          <p className="text-xs uppercase tracking-wider text-[var(--color-text-muted)]">UI</p>
          <div className="flex items-center justify-between gap-4 text-sm text-[var(--color-text)]">
            <span>{theme === "dark" ? "Dark mode" : "Light mode"}</span>
            <button
              type="button"
              role="switch"
              aria-checked={theme === "dark"}
              aria-label="Toggle dark mode"
              onClick={() => onThemeChange(theme === "dark" ? "light" : "dark")}
              className={`relative flex h-7 w-14 items-center rounded-full p-1 transition-colors ${theme === "dark" ? "bg-[var(--color-accent)]" : "bg-[var(--color-border)]"}`}
            >
              <span className={`grid h-5 w-5 place-items-center rounded-full bg-[var(--color-switch-thumb)] text-[var(--color-background)] shadow-sm transition-transform duration-200 ${theme === "dark" ? "translate-x-7" : "translate-x-0"}`}>
                {theme === "dark" ? <LuMoon className="h-3 w-3" aria-hidden="true" /> : <LuSun className="h-3 w-3" aria-hidden="true" />}
              </span>
            </button>
          </div>
        </div>}
      </section>
    </div>
  );
}
