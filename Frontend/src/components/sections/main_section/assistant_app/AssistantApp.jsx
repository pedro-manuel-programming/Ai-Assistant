import { useLayoutEffect, useRef, useState } from "react";

export default function AssistantApp({ app, api }) {
  const iframeRef = useRef(null);
  const isMath = app?.resourceUri === "ui://native/render-math";
  const [frameHeight, setFrameHeight] = useState(isMath ? 96 : 400);
  const theme = document.documentElement.dataset.theme || "dark";

  useLayoutEffect(() => {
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
          params: Array.isArray(result?.content) ? result : {
            content: Array.isArray(result) && result.every(item => typeof item?.type === "string")
              ? result
              : [{ type: "text", text: typeof result === "string" ? result : JSON.stringify(result) }],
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
            hostContext: { displayMode: "inline", platform: "web", theme: theme === "light" ? "light" : "dark" },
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
          setFrameHeight(Math.min(Math.max(height, 96), 900));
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
          const target = message.params?.url;
          if (typeof target !== "string" || !target.trim()) throw new Error("Missing URL");
          const url = new URL(target, window.location.origin);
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
  }, [api, app, theme]);

  if (!app?.content) return null;
  let html = app.content;
  if (isMath) html = applyTheme(html, theme);
  if (app.resourceUri === "ui://cesium-map/mcp-app.html") {
    // Cesium 1.123 emits bare worker imports under srcdoc. Use its synchronous
    // ellipsoid mesh path and omit the InfoBox, which needs nested DOM access.
    html = html.replace(/new Cesium\.Viewer\(["']cesiumContainer["'],\s*\{/, `new ((() => {
      const terrain = Cesium.HeightmapTerrainData.prototype;
      if (Cesium.VERSION === '1.123' && terrain._createMeshSync) {
        terrain.createMesh = async function(options) { return this._createMeshSync(options); };
      }
      return Cesium.Viewer;
    })())('cesiumContainer',{infoBox:false,`);
  }

  return (
    <div className="overflow-hidden rounded-2xl bg-[var(--color-background)]">
      <iframe
        ref={iframeRef}
        title="MCP App"
        srcDoc={html}
        sandbox="allow-scripts allow-forms allow-pointer-lock"
        allow="fullscreen"
        style={{ height: `${frameHeight}px` }}
        className="block w-full border-0"
      />
    </div>
  );
}

function applyTheme(html, theme) {
  const dark = theme !== "light";
  const background = dark ? "#0f0f0f" : "#ffffff";
  const text = dark ? "#ececec" : "#2d2d2d";
  // srcDoc avoids a blob pathname containing the origin. The sandbox isolates the DOM.
  const resize = `<script>window.addEventListener('load', () => {
    parent.postMessage({jsonrpc:'2.0', method:'ui/notifications/size-changed',
      params:{height:Math.max(document.documentElement.scrollHeight, document.body.scrollHeight)}}, '*');
  }, {once:true});</script>`;
  const style = `<style>html,body{background:${background}!important;color:${text}!important;scrollbar-color:#6b7280 transparent;scrollbar-width:thin;}body{margin:0;padding:1rem;text-align:left;font-size:1rem;line-height:1.5;white-space:pre-wrap;}body::-webkit-scrollbar{width:8px;}body::-webkit-scrollbar-track{background:transparent;}body::-webkit-scrollbar-thumb{background:#6b7280;border:2px solid transparent;border-radius:999px;background-clip:padding-box;}body::-webkit-scrollbar-thumb:hover{background:#9ca3af;background-clip:padding-box;}math{color:${text}!important;font-size:1em;}</style>`;
  return html.includes("</head>")
    ? html.replace("</head>", `${resize}${style}</head>`)
    : `${resize}${style}${html}`;
}
