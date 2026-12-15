import { useEffect, useRef, useState } from "react";

export default function AssistantApp({ app, api, persisted = false, storedResponseId = null }) {
  const iframeRef = useRef(null);
  const [resourceHtml, setResourceHtml] = useState(null);
  const resourceUrl = persisted && storedResponseId
    ? `${api.client.baseUrl}/mcp-apps/stored-resource/${storedResponseId}`
    : !persisted && app?.user && app?.mcpName && app?.toolName
    ? `${api.client.baseUrl}/mcp-apps/resource?${new URLSearchParams({
      user: app.user,
      mcpName: app.mcpName,
      toolName: app.toolName,
    })}`
    : null;

  useEffect(() => {
    if (!resourceUrl) {
      setResourceHtml(null);
      return undefined;
    }
    const controller = new AbortController();
    api.client.send(new URL(resourceUrl).pathname + new URL(resourceUrl).search, {
      signal: controller.signal,
    }).then(async response => {
      if (!response.ok) throw new Error(`MCP app resource failed with status ${response.status}`);
      setResourceHtml(await response.text());
    }).catch(() => {
      if (!controller.signal.aborted) setResourceHtml(null);
    });
    return () => controller.abort();
  }, [api, resourceUrl]);

  useEffect(() => {
    const send = (source, message) => source.postMessage(message, "*");
    const parseValue = (value) => {
      if (typeof value !== "string") return value;
      try { return JSON.parse(value); } catch { return value; }
    };
    const sendToolState = (source) => {
      if (app.toolInput) {
        send(source, {
          jsonrpc: "2.0",
          method: "ui/notifications/tool-input",
          params: { arguments: parseValue(app.toolInput) || {} },
        });
      }
      if (app.toolResult) {
        const result = parseValue(app.toolResult);
        send(source, {
          jsonrpc: "2.0",
          method: "ui/notifications/tool-result",
          params: result?.content ? result : {
            content: [{ type: "text", text: String(result ?? "") }],
          },
        });
      }
    };

    const handleMessage = (event) => {
      if (event.source !== iframeRef.current?.contentWindow) return;
      const message = event.data;
      if (!message || message.jsonrpc !== "2.0") return;

      if (message.method === "ui/initialize" || message.method === "initialize") {
        send(event.source, {
          jsonrpc: "2.0",
          id: message.id,
          result: {
            protocolVersion: "2025-11-25",
            hostInfo: { name: "harnness", version: "0.1.0" },
            hostCapabilities: {
              updateModelContext: {},
              serverTools: {},
            },
            hostContext: { displayMode: "inline", platform: "web" },
          },
        });
        return;
      }

      if (message.method === "ui/notifications/initialized") {
        sendToolState(event.source);
        return;
      }

      if (message.method === "ui/update-model-context") {
        send(event.source, { jsonrpc: "2.0", id: message.id, result: {} });
        return;
      }

      if (message.method === "tools/list") {
        api.client.get("/mcp-apps/tools/list", {
          user: app.user,
          mcpName: app.mcpName,
        }).then((tools) => send(event.source, {
          jsonrpc: "2.0", id: message.id, result: { tools },
        })).catch((error) => send(event.source, {
          jsonrpc: "2.0", id: message.id,
          error: { code: -32000, message: error.message },
        }));
        return;
      }

      if (message.method === "tools/call") {
        const params = message.params || {};
        api.client.post("/mcp-apps/tools/call", {
          user: app.user,
          lab_id: app.labId,
          mcpName: app.mcpName,
          toolName: params.name,
          arguments: params.arguments || {},
        }).then((result) => send(event.source, {
          jsonrpc: "2.0", id: message.id, result,
        })).catch((error) => send(event.source, {
          jsonrpc: "2.0", id: message.id,
          error: { code: -32000, message: error.message },
        }));
        return;
      }

      if (message.method === "ui/notifications/size-changed") {
        const height = Number(message.params?.height);
        if (Number.isFinite(height) && height > 0) {
          iframeRef.current.style.height = `${Math.min(Math.max(height, 160), 900)}px`;
        }
        return;
      }

      if (message.method === "ui/request-display-mode") {
        send(event.source, {
          jsonrpc: "2.0", id: message.id, result: { mode: "inline" },
        });
        return;
      }

      if (message.method === "ui/open-link") {
        try {
          const url = new URL(message.params?.url);
          if (!["http:", "https:"].includes(url.protocol)) throw new Error("Unsupported URL");
          window.open(url.href, "_blank", "noopener,noreferrer");
          send(event.source, { jsonrpc: "2.0", id: message.id, result: {} });
        } catch (error) {
          send(event.source, {
            jsonrpc: "2.0", id: message.id,
            error: { code: -32000, message: error.message },
          });
        }
        return;
      }

      if (message.method === "ui/download-file") {
        try {
          const resource = message.params?.contents?.[0]?.resource;
          if (!resource) throw new Error("Download content is missing");
          const binary = resource.blob ? atob(resource.blob) : null;
          const bytes = binary
            ? Uint8Array.from(binary, character => character.charCodeAt(0))
            : new TextEncoder().encode(resource.text || "");
          const url = URL.createObjectURL(new Blob([bytes], {
            type: resource.mimeType || "application/octet-stream",
          }));
          const link = document.createElement("a");
          link.href = url;
          link.download = resource.uri?.split("/").pop() || "download";
          link.click();
          URL.revokeObjectURL(url);
          send(event.source, { jsonrpc: "2.0", id: message.id, result: {} });
        } catch (error) {
          send(event.source, {
            jsonrpc: "2.0", id: message.id,
            error: { code: -32000, message: error.message },
          });
        }
        return;
      }

      if (message.method === "ui/message" || message.method === "ping") {
        send(event.source, { jsonrpc: "2.0", id: message.id, result: {} });
      }
    };

    window.addEventListener("message", handleMessage);
    return () => window.removeEventListener("message", handleMessage);
  }, [api, app]);

  if (!app?.content) return null;

  return (
    <div className="overflow-hidden rounded-2xl border border-[var(--color-border)] bg-white shadow-sm">
      <iframe
        ref={iframeRef}
        title="MCP App"
        srcDoc={resourceHtml || app.content}
        sandbox="allow-scripts allow-same-origin"
        className="h-[min(70vh,640px)] w-full border-0"
      />
    </div>
  );
}
