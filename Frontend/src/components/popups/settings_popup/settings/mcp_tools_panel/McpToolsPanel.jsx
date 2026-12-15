import { LuSearch, LuWrench } from "react-icons/lu";

export default function McpToolsPanel({
  mcp,
  tools,
  toolsLoading,
  toolListSearch,
  setToolListSearch,
  editTool,
  editingTool,
  toolEditName,
  setToolEditName,
  toolEditPermission,
  setToolEditPermission,
  toolEditSaving,
  toolEditError,
  onSaveTool,
}) {
  return (
    <div className="grid min-h-full content-start gap-5">
      <div>
        <div className="flex items-center gap-3">
          <LuWrench
            className="h-8 w-8 text-[var(--color-accent)]"
            aria-hidden="true"
          />
          <h1 className="text-3xl font-semibold uppercase tracking-tight text-[var(--color-text)]">
            {mcp?.name}
          </h1>
        </div>
        <p className="mt-2 text-sm text-[var(--color-text-muted)]">
          Tools discovered in this MCP server.
        </p>
      </div>
      {editingTool ? (
        <form
          onSubmit={onSaveTool}
          className="grid gap-4 rounded-xl border border-[var(--color-border)] bg-[var(--color-surface-elevated)] p-4"
        >
          <p className="text-xs font-semibold uppercase tracking-wider text-[var(--color-accent)]">
            Edit tool
          </p>
          <label className="grid gap-1.5 text-xs text-[var(--color-text-muted)]">
            Name
            <input
              value={toolEditName}
              onChange={(event) => setToolEditName(event.target.value)}
              className="rounded-lg border border-[var(--color-border)] bg-[var(--color-surface)] px-3 py-2 text-sm text-[var(--color-text)]"
            />
          </label>
          <label className="grid gap-1.5 text-xs text-[var(--color-text-muted)]">
            Permission
            <select
              value={toolEditPermission}
              onChange={(event) => setToolEditPermission(event.target.value)}
              className="rounded-lg border border-[var(--color-border)] bg-[var(--color-surface)] px-3 py-2 text-sm text-[var(--color-text)]"
            >
              <option>ASK</option>
              <option>ALLOW_ALWAYS</option>
              <option>DECISION_MODEL</option>
              <option>DENY</option>
            </select>
          </label>
          {toolEditError && (
            <p className="text-xs text-[var(--color-danger)]">
              {toolEditError}
            </p>
          )}
          <div className="flex justify-end gap-2">
            <button
              type="button"
              onClick={() => editTool(null)}
              className="rounded-lg border border-[var(--color-border)] px-3 py-2 text-xs text-[var(--color-text-muted)]"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={toolEditSaving}
              className="rounded-lg bg-[var(--color-accent)] px-3 py-2 text-xs text-white"
            >
              {toolEditSaving ? "Saving..." : "Save changes"}
            </button>
          </div>
        </form>
      ) : (
        <>
          <label className="flex items-center gap-2 rounded-xl border border-[var(--color-border)] bg-[var(--color-surface-elevated)] px-3 py-2.5">
            <LuSearch
              className="h-4 w-4 text-[var(--color-text-muted)]"
              aria-hidden="true"
            />
            <input
              value={toolListSearch}
              onChange={(event) => setToolListSearch(event.target.value)}
              placeholder="Search tools..."
              className="min-w-0 flex-1 bg-transparent text-sm text-[var(--color-text)] outline-none"
            />
          </label>
          {toolsLoading && (
            <p className="text-sm text-[var(--color-text-muted)]">
              Loading tools...
            </p>
          )}
          {!toolsLoading && !tools.length && (
            <p className="text-sm text-[var(--color-text-muted)]">
              No tools discovered.
            </p>
          )}
          {tools
            .filter(
              (tool) =>
                !toolListSearch ||
                tool.name.toLowerCase().includes(toolListSearch.toLowerCase()),
            )
            .map((tool) => (
              <div
                key={tool.id ?? tool.name}
                className="flex items-center justify-between gap-3 rounded-xl border border-[var(--color-border)] bg-[var(--color-surface-elevated)] px-4 py-3"
              >
                <div className="min-w-0">
                  <p className="truncate text-sm font-semibold uppercase text-[var(--color-text)]">
                    {tool.name}
                  </p>
                  <p className="mt-1 text-xs text-[var(--color-text-muted)]">
                    {tool.permission}
                  </p>
                </div>
                <button
                  type="button"
                  onClick={() => editTool(tool)}
                  className="rounded-lg border border-[var(--color-border)] px-3 py-1.5 text-xs text-[var(--color-text-muted)]"
                >
                  Edit
                </button>
              </div>
            ))}
        </>
      )}
    </div>
  );
}
