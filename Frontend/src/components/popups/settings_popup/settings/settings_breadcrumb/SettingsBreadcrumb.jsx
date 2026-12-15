export default function SettingsBreadcrumb({
  panel,
  selectedMcp,
  onHome,
  onMcp,
}) {
  return (
    <nav
      className="mb-8 flex items-center gap-2 pr-12 text-sm font-semibold"
      aria-label="Settings path"
    >
      <button
        type="button"
        onClick={onHome}
        className="text-[var(--color-text-muted)] hover:text-[var(--color-text)]"
      >
        Settings
      </button>
      <span className="text-[var(--color-text-muted)]">/</span>
      {panel === "tools" && selectedMcp ? (
        <>
          <button
            type="button"
            onClick={onMcp}
            className="text-[var(--color-text-muted)] hover:text-[var(--color-text)]"
          >
            MCP
          </button>
          <span className="text-[var(--color-text-muted)]">/</span>
          <span className="truncate text-[var(--color-accent)]">
            {selectedMcp.name}
          </span>
        </>
      ) : (
        <span className="text-[var(--color-accent)]">
          {panel === "ui"
            ? "UI"
            : panel === "tools-create"
              ? "Register MCP"
              : panel === "native-tools"
                ? "Native-Tools"
              : panel === "tools"
                ? "MCP"
                : "User Data"}
        </span>
      )}
    </nav>
  );
}
