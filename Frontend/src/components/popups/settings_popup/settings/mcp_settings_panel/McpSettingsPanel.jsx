import {
  LuBox,
  LuCloud,
  LuEllipsis,
  LuLayers3,
  LuPlay,
  LuPlus,
  LuSearch,
  LuSquare,
  LuWrench,
} from "react-icons/lu";
import McpToolsPanel from "../mcp_tools_panel/McpToolsPanel.jsx";

export default function McpSettingsPanel({
  selectedMcpId,
  mcps,
  tools,
  toolsLoading,
  toolsError,
  toolSearch,
  setToolSearch,
  toolFilter,
  setToolFilter,
  selectMcp,
  mcpStatuses,
  mcpActionId,
  toggleLocalMcp,
  openMcpMenuId,
  setOpenMcpMenuId,
  deleteMcp,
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
  onRegister,
  title = "Installed MCP",
  actionLabel = "Register MCP",
  removeLabel = "Delete",
  defaultMcps = [],
  defaultToolSearch = "",
  setDefaultToolSearch,
  defaultToolFilter = "all",
  setDefaultToolFilter,
  addDefaultMcp,
}) {
  if (selectedMcpId) {
    const mcp = mcps.find((item) => item.id === selectedMcpId);
    return (
      <McpToolsPanel
        mcp={mcp}
        tools={tools}
        toolsLoading={toolsLoading}
        toolListSearch={toolListSearch}
        setToolListSearch={setToolListSearch}
        editTool={editTool}
        editingTool={editingTool}
        toolEditName={toolEditName}
        setToolEditName={setToolEditName}
        toolEditPermission={toolEditPermission}
        setToolEditPermission={setToolEditPermission}
        toolEditSaving={toolEditSaving}
        toolEditError={toolEditError}
        onSaveTool={onSaveTool}
      />
    );
  }

  return (
    <div className="grid min-h-full content-start gap-5">
      <div className="flex items-start justify-between gap-4">
        <div>
          <div className="flex items-center gap-3">
            <LuLayers3
              className="h-8 w-8 text-[var(--color-accent)]"
              aria-hidden="true"
            />
            <h1 className="text-3xl font-semibold tracking-tight text-[var(--color-text)]">
              {title}
            </h1>
          </div>
          <p className="mt-2 text-sm text-[var(--color-text-muted)]">
            Discover, register, and manage your installed MCP servers and tools.
          </p>
        </div>
        <button
          type="button"
          onClick={onRegister}
          className="flex shrink-0 items-center gap-2 rounded-xl bg-[var(--color-accent)] px-4 py-3 text-sm font-semibold text-white hover:opacity-90"
        >
          <LuPlus className="h-4 w-4" aria-hidden="true" />
          {actionLabel}
        </button>
      </div>
      <div className="flex flex-col gap-3 lg:flex-row">
        <label className="flex min-w-0 flex-1 items-center gap-2 rounded-xl border border-[var(--color-border)] bg-[var(--color-surface-elevated)] px-3 py-2.5">
          <LuSearch
            className="h-4 w-4 text-[var(--color-text-muted)]"
            aria-hidden="true"
          />
          <input
            value={toolSearch}
            onChange={(event) => setToolSearch(event.target.value)}
            placeholder="Search MCP tools..."
            className="min-w-0 flex-1 bg-transparent text-sm text-[var(--color-text)] outline-none"
          />
        </label>
        <div className="flex rounded-xl border border-[var(--color-border)] bg-[var(--color-surface-elevated)] p-1">
          {[
            ["all", "All", mcps.length],
            [
              "local",
              "Local",
              mcps.filter((mcp) => mcp.type === "local").length,
            ],
            [
              "remote",
              "Remote",
              mcps.filter((mcp) => mcp.type === "remote").length,
            ],
          ].map(([value, label, count]) => (
            <button
              key={value}
              type="button"
              onClick={() => setToolFilter(value)}
              className={`relative rounded-lg px-3 py-2 text-sm ${toolFilter === value ? "bg-[var(--color-accent)] text-white" : "text-[var(--color-text-muted)]"}`}
            >
              {label}
              <span className="absolute -right-2 -top-2 rounded-full border-2 border-[var(--color-surface)] bg-[var(--color-accent)] px-1.5 py-0.5 text-[10px] font-bold text-white">
                {count}
              </span>
            </button>
          ))}
        </div>
      </div>
      {toolsLoading && (
        <p className="text-sm text-[var(--color-text-muted)]">
          Loading tools...
        </p>
      )}
      {toolsError && (
        <p className="rounded-xl border border-[var(--color-danger)]/30 bg-[var(--color-danger)]/10 p-3 text-sm text-[var(--color-danger)]">
          {toolsError}
        </p>
      )}
      {!toolsLoading && !toolsError && !mcps.length && (
        <p className="rounded-xl border border-[var(--color-border)] p-5 text-sm text-[var(--color-text-muted)]">
          No MCP servers are registered.
        </p>
      )}
      <div className="grid gap-3">
        {mcps
          .filter(
            (mcp) =>
              (toolFilter === "all" || mcp.type === toolFilter) &&
              (!toolSearch ||
                mcp.name.toLowerCase().includes(toolSearch.toLowerCase())),
          )
          .map((mcp, index) => {
            const running = ["READY", "STARTING"].includes(
              mcpStatuses[mcp.id]?.status,
            );
            const Icon =
              mcp.type === "remote" ? LuCloud : index % 2 ? LuBox : LuLayers3;
            return (
              <div
                key={mcp.id ?? mcp.name}
                role="button"
                tabIndex={0}
                onClick={() => selectMcp(mcp)}
                onKeyDown={(event) => event.key === "Enter" && selectMcp(mcp)}
                className="flex cursor-pointer items-center gap-3 rounded-2xl border border-[var(--color-border)] bg-[var(--color-surface-elevated)] p-3 hover:bg-[var(--color-surface-hover)]"
              >
                <div className="grid h-12 w-12 shrink-0 place-items-center rounded-xl bg-violet-500/10 text-violet-400">
                  <Icon className="h-6 w-6" aria-hidden="true" />
                </div>
                <div className="min-w-0 flex-1">
                  <p className="truncate text-base font-semibold text-[var(--color-text)]">
                    {mcp.name}
                  </p>
                  <p className="mt-1 text-sm text-[var(--color-text-muted)]">
                    Click to discover tools
                  </p>
                </div>
                <span className="hidden rounded-full border border-[var(--color-border)] px-3 py-1.5 text-xs uppercase text-[var(--color-text-muted)] sm:inline-flex">
                  {mcp.type}
                </span>
                {mcp.type === "local" && (
                  <button
                    type="button"
                    disabled={mcpActionId === mcp.id}
                    onClick={(event) => {
                      event.stopPropagation();
                      toggleLocalMcp(mcp);
                    }}
                    className={`grid h-10 w-10 place-items-center rounded-xl border disabled:opacity-50 ${running ? "border-red-400/40 bg-red-500/15 text-red-400" : "border-emerald-400/40 bg-emerald-500/15 text-emerald-400"}`}
                  >
                    {running ? (
                      <LuSquare className="h-4 w-4" />
                    ) : (
                      <LuPlay className="h-4 w-4" />
                    )}
                  </button>
                )}
                <div className="relative">
                  <button
                    type="button"
                    onClick={(event) => {
                      event.stopPropagation();
                      setOpenMcpMenuId(
                        openMcpMenuId === mcp.id ? null : mcp.id,
                      );
                    }}
                    className="grid h-10 w-10 place-items-center rounded-xl border border-[var(--color-border)] text-[var(--color-text-muted)]"
                  >
                    <LuEllipsis className="h-5 w-5" />
                  </button>
                  {openMcpMenuId === mcp.id && (
                    <div className="absolute right-0 top-12 z-10 w-32 rounded-lg border border-[var(--color-border)] bg-[var(--color-surface)] p-1 shadow-xl">
                      <button
                        type="button"
                        onClick={(event) => {
                          event.stopPropagation();
                          deleteMcp(mcp);
                        }}
                        className="w-full rounded-md px-3 py-2 text-left text-xs text-[var(--color-danger)]"
                      >
                        {removeLabel}
                      </button>
                    </div>
                  )}
                </div>
              </div>
            );
          })}
      </div>
      {defaultMcps.length > 0 && (
        <div className="grid gap-4 border-t border-[var(--color-border)] pt-5">
          <div>
            <h2 className="text-xl font-semibold text-[var(--color-text)]">
              Installed MCP
            </h2>
            <p className="mt-1 text-sm text-[var(--color-text-muted)]">
              Add installed MCP servers from the default lab to this lab.
            </p>
          </div>
          <div className="flex flex-col gap-3 lg:flex-row">
            <label className="flex min-w-0 flex-1 items-center gap-2 rounded-xl border border-[var(--color-border)] bg-[var(--color-surface-elevated)] px-3 py-2.5">
              <LuSearch
                className="h-4 w-4 text-[var(--color-text-muted)]"
                aria-hidden="true"
              />
              <input
                value={defaultToolSearch}
                onChange={(event) => setDefaultToolSearch(event.target.value)}
                placeholder="Search default MCPs..."
                className="min-w-0 flex-1 bg-transparent text-sm text-[var(--color-text)] outline-none"
              />
            </label>
            <div className="flex rounded-xl border border-[var(--color-border)] bg-[var(--color-surface-elevated)] p-1">
              {[
                ["all", "All"],
                ["local", "Local"],
                ["remote", "Remote"],
              ].map(([value, label]) => (
                <button
                  key={value}
                  type="button"
                  onClick={() => setDefaultToolFilter(value)}
                  className={`rounded-lg px-3 py-2 text-sm ${defaultToolFilter === value ? "bg-[var(--color-accent)] text-white" : "text-[var(--color-text-muted)]"}`}
                >
                  {label}
                </button>
              ))}
            </div>
          </div>
          <div className="grid gap-3">
            {defaultMcps
              .filter(
                (mcp) =>
                  (defaultToolFilter === "all" ||
                    mcp.type === defaultToolFilter) &&
                  (!defaultToolSearch ||
                    mcp.name
                      .toLowerCase()
                      .includes(defaultToolSearch.toLowerCase())),
              )
              .map((mcp) => (
                <div
                  key={mcp.id}
                  className="flex items-center justify-between gap-3 rounded-2xl border border-[var(--color-border)] bg-[var(--color-surface-elevated)] p-3"
                >
                  <div>
                    <p className="text-base font-semibold text-[var(--color-text)]">
                      {mcp.name}
                    </p>
                    <p className="mt-1 text-xs uppercase text-[var(--color-text-muted)]">
                      {mcp.type}
                    </p>
                  </div>
                  <button
                    type="button"
                    onClick={() => addDefaultMcp(mcp)}
                    className="rounded-lg bg-[var(--color-accent)] px-3 py-2 text-xs font-semibold text-white"
                  >
                    Add
                  </button>
                </div>
              ))}
          </div>
        </div>
      )}
    </div>
  );
}
