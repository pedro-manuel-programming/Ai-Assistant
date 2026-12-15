import { LuMonitor, LuMoon, LuSun } from "react-icons/lu";

export default function UiSettingsPanel({ theme, onThemeChange }) {
  return (
    <div className="grid gap-5">
      <div>
        <div className="flex items-center gap-3">
          <LuMonitor
            className="h-8 w-8 text-[var(--color-accent)]"
            aria-hidden="true"
          />
          <h1 className="text-3xl font-semibold tracking-tight text-[var(--color-text)]">
            UI
          </h1>
        </div>
        <p className="mt-2 text-sm text-[var(--color-text-muted)]">
          Customize the appearance and theme.
        </p>
      </div>
      <div className="grid gap-3 rounded-xl border border-[var(--color-border)] bg-[var(--color-surface-elevated)] p-3">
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
            <span
              className={`grid h-5 w-5 place-items-center rounded-full bg-[var(--color-switch-thumb)] text-[var(--color-background)] shadow-sm transition-transform duration-200 ${theme === "dark" ? "translate-x-7" : "translate-x-0"}`}
            >
              {theme === "dark" ? (
                <LuMoon className="h-3 w-3" aria-hidden="true" />
              ) : (
                <LuSun className="h-3 w-3" aria-hidden="true" />
              )}
            </span>
          </button>
        </div>
      </div>
    </div>
  );
}
