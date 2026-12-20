import { LuChevronDown, LuSlidersHorizontal } from "react-icons/lu";

export default function McpRegistrationPanel({
  values,
  setters,
  onSubmit,
  onCancel,
}) {
  const {
    mcpName,
    mcpType,
    mcpBuilder,
    mcpArgs,
    mcpEnvText,
    mcpUrl,
    advancedOpen,
    mcpTransport,
    authMethod,
    authToken,
    authHeaderName,
    authHeaderValue,
    mcpFormError,
    mcpSaving,
  } = values;
  return (
    <form
      className="grid gap-3 rounded-xl border border-[var(--color-border)] bg-[var(--color-surface-elevated)] p-3"
      onSubmit={onSubmit}
    >
      <div className="flex items-center justify-between">
        <p className="text-xs uppercase tracking-wider text-[var(--color-text-muted)]">
          Register MCP
        </p>
        <span className="text-xs text-[var(--color-text-muted)]">
          Default lab
        </span>
      </div>
      <label className="grid gap-1 text-xs text-[var(--color-text-muted)]">
        Name
        <input
          required
          value={mcpName}
          onChange={(event) => setters.setMcpName(event.target.value)}
          className="rounded-lg border border-[var(--color-border)] bg-[var(--color-surface)] px-3 py-2 text-sm text-[var(--color-text)]"
          placeholder="filesystem"
        />
      </label>
      <div className="grid gap-1 text-xs text-[var(--color-text-muted)]">
        Type
        <div className="grid grid-cols-2 gap-2">
          {[
            ["local", "Local"],
            ["remote", "Remote"],
          ].map(([value, label]) => (
            <button
              key={value}
              type="button"
              onClick={() => setters.setMcpType(value)}
              className={`rounded-full border px-3 py-2 text-sm ${mcpType === value ? "border-[var(--color-accent)] bg-[var(--color-accent)] text-white" : "border-[var(--color-border)] bg-[var(--color-surface)] text-[var(--color-text-muted)]"}`}
            >
              {label}
            </button>
          ))}
        </div>
      </div>
      {mcpType === "local" && (
        <>
          <label className="grid gap-1 text-xs text-[var(--color-text-muted)]">
            Builder
            <select
              required
              value={mcpBuilder}
              onChange={(event) => setters.setMcpBuilder(event.target.value)}
              className="rounded-lg border border-[var(--color-border)] bg-[var(--color-surface)] px-3 py-2 text-sm text-[var(--color-text)]"
            >
              <option value="npx">npx</option>
              <option value="npm">npm</option>
              <option value="python">Python</option>
              <option value="cargo">Cargo</option>
              <option value="go">Go</option>
            </select>
          </label>
          <label className="grid gap-1 text-xs text-[var(--color-text-muted)]">
            Arguments
            <input
              required
              value={mcpArgs}
              onChange={(event) => setters.setMcpArgs(event.target.value)}
              className="rounded-lg border border-[var(--color-border)] bg-[var(--color-surface)] px-3 py-2 text-sm text-[var(--color-text)]"
              placeholder={mcpBuilder.startsWith("npx") ? "-y @modelcontextprotocol/server-filesystem /tmp" : "Arguments passed to the selected builder"}
            />
          </label>
          <label className="grid gap-1 text-xs text-[var(--color-text-muted)]">
            Environment variables
            <textarea
              value={mcpEnvText}
              onChange={(event) => setters.setMcpEnvText(event.target.value)}
              rows={4}
              className="rounded-lg border border-[var(--color-border)] bg-[var(--color-surface)] px-3 py-2 font-mono text-sm text-[var(--color-text)]"
              placeholder={'SEARXNG_URL=https://search.example.com\nAPI_KEY=secret'}
            />
            <span className="text-[11px] text-[var(--color-text-muted)]">One KEY=VALUE pair per line. Values are stored with the MCP configuration.</span>
          </label>
        </>
      )}
      {mcpType === "remote" && (
        <>
          <label className="grid gap-1 text-xs text-[var(--color-text-muted)]">
            URL
            <input
              required
              type="url"
              value={mcpUrl}
              onChange={(event) => setters.setMcpUrl(event.target.value)}
              className="rounded-lg border border-[var(--color-border)] bg-[var(--color-surface)] px-3 py-2 text-sm text-[var(--color-text)]"
              placeholder="http://localhost:3000/sse"
            />
          </label>
          <button
            type="button"
            onClick={() => setters.setAdvancedOpen((open) => !open)}
            className="flex items-center justify-between py-1 text-left text-xs text-[var(--color-text-muted)]"
          >
            <span className="flex items-center gap-1">
              <LuSlidersHorizontal className="h-3 w-3" />
              Advanced
            </span>
            <LuChevronDown
              className={`h-3 w-3 ${advancedOpen ? "rotate-180" : ""}`}
            />
          </button>
          {advancedOpen && (
            <>
              <label className="grid gap-1 text-xs text-[var(--color-text-muted)]">
                Transport
                <select
                  value={mcpTransport}
                  onChange={(event) =>
                    setters.setMcpTransport(event.target.value)
                  }
                  className="rounded-lg border border-[var(--color-border)] bg-[var(--color-surface)] px-3 py-2 text-sm text-[var(--color-text)]"
                >
                  <option>AUTO</option>
                  <option>SSE</option>
                  <option>STREAMABLE_HTTP</option>
                </select>
              </label>
              <label className="grid gap-1 text-xs text-[var(--color-text-muted)]">
                Authentication
                <select
                  value={authMethod}
                  onChange={(event) =>
                    setters.setAuthMethod(event.target.value)
                  }
                  className="rounded-lg border border-[var(--color-border)] bg-[var(--color-surface)] px-3 py-2 text-sm text-[var(--color-text)]"
                >
                  <option>NONE</option>
                  <option>BEARER</option>
                  <option>API_KEY</option>
                </select>
              </label>
              {authMethod === "BEARER" && (
                <label className="grid gap-1 text-xs text-[var(--color-text-muted)]">
                  Token
                  <input
                    required
                    type="password"
                    value={authToken}
                    onChange={(event) =>
                      setters.setAuthToken(event.target.value)
                    }
                    className="rounded-lg border border-[var(--color-border)] bg-[var(--color-surface)] px-3 py-2 text-sm text-[var(--color-text)]"
                  />
                </label>
              )}
              {authMethod === "API_KEY" && (
                <>
                  <label className="grid gap-1 text-xs text-[var(--color-text-muted)]">
                    Header name
                    <input
                      required
                      value={authHeaderName}
                      onChange={(event) =>
                        setters.setAuthHeaderName(event.target.value)
                      }
                      className="rounded-lg border border-[var(--color-border)] bg-[var(--color-surface)] px-3 py-2 text-sm text-[var(--color-text)]"
                    />
                  </label>
                  <label className="grid gap-1 text-xs text-[var(--color-text-muted)]">
                    Header value
                    <input
                      required
                      type="password"
                      value={authHeaderValue}
                      onChange={(event) =>
                        setters.setAuthHeaderValue(event.target.value)
                      }
                      className="rounded-lg border border-[var(--color-border)] bg-[var(--color-surface)] px-3 py-2 text-sm text-[var(--color-text)]"
                    />
                  </label>
                </>
              )}
            </>
          )}
        </>
      )}
      {mcpFormError && (
        <p className="text-xs text-[var(--color-danger)]">{mcpFormError}</p>
      )}
      <div className="flex justify-end gap-2">
        <button
          type="button"
          onClick={onCancel}
          className="rounded-lg border border-[var(--color-border)] px-3 py-2 text-xs text-[var(--color-text-muted)]"
        >
          Cancel
        </button>
        <button
          type="submit"
          disabled={mcpSaving}
          className="rounded-lg bg-[var(--color-accent)] px-3 py-2 text-xs font-medium text-white"
        >
          {mcpSaving ? "Registering..." : "Register"}
        </button>
      </div>
    </form>
  );
}
