import { useState } from "react";
import { LuSettings } from "react-icons/lu";

export default function SettingsNavigation({
  title = "Settings",
  subtitle = "Configure your experience",
  items,
  activePath,
  initialPath = items?.[0]?.value,
  onNavigate,
  routes,
  children,
}) {
  const [internalPath, setInternalPath] = useState(initialPath);
  const currentPath = activePath ?? internalPath;
  const navigate = (path) => {
    setInternalPath(path);
    onNavigate?.(path);
  };
  const route = routes?.find((item) => item.path === currentPath);
  return (
    <div className="col-span-full grid h-full min-h-0 min-w-0 w-full md:grid-cols-[250px_minmax(0,1fr)]">
      <aside className="grid h-full content-start gap-1 border-r border-[var(--color-border)] bg-[var(--color-surface-elevated)] p-2 pt-4">
        <div className="mb-2 px-2 py-3">
          <div className="flex items-center gap-3">
            <LuSettings className="h-8 w-8 text-[var(--color-accent)]" />
            <div>
              <h2 className="text-lg font-semibold text-[var(--color-text)]">
                {title}
              </h2>
              <p className="text-[10px] text-[var(--color-text-muted)]">
                {subtitle}
              </p>
            </div>
          </div>
        </div>
        {items.map(({ value, label, description, Icon }) => {
          const active =
            currentPath === value ||
            (value === "tools" && currentPath === "tools-create");
          return (
            <button
              key={value}
              type="button"
              onClick={() => navigate(value)}
              className={`rounded-lg px-3 py-2.5 text-left ${active ? "bg-[var(--color-accent)] text-white" : "text-[var(--color-text)] hover:bg-[var(--color-surface-hover)]"}`}
            >
              <div className="flex items-center gap-3">
                <Icon className="h-5 w-5" />
                <div>
                  <p className="text-sm font-medium">{label}</p>
                  <p
                    className={`text-xs ${active ? "text-white/75" : "text-[var(--color-text-muted)]"}`}
                  >
                    {description}
                  </p>
                </div>
              </div>
            </button>
          );
        })}
      </aside>
      <main className="h-full min-w-0 overflow-y-auto p-8">
        {route?.component ?? children}
      </main>
    </div>
  );
}
