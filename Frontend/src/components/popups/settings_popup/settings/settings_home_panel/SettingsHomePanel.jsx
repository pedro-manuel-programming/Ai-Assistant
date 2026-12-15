export default function SettingsHomePanel({ email, onSelect, toolsLabel = "Installed MCP" }) {
  const items = [
    ["user", "User Data", email],
    ["ui", "UI", "Appearance and theme"],
    ["tools", toolsLabel, `Manage ${toolsLabel.toLowerCase()} tools`],
  ];
  return (
    <div className="grid gap-2">
      {items.map(([value, label, description]) => (
        <button
          key={value}
          type="button"
          onClick={() => onSelect(value)}
          className="rounded-xl border border-[var(--color-border)] bg-[var(--color-surface-elevated)] p-3 text-left transition-colors hover:bg-[var(--color-surface-hover)]"
        >
          <p className="text-sm font-medium text-[var(--color-text)]">
            {label}
          </p>
          <p className="mt-1 truncate text-xs text-[var(--color-text-muted)]">
            {description}
          </p>
        </button>
      ))}
    </div>
  );
}
