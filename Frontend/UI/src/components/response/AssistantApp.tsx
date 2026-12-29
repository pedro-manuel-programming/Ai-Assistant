import { useLayoutEffect, useMemo, useRef, useState } from "react";
import type { McpApp } from "@harnness/sdk-vite-jsx";
import { harnness } from "@/logic/harnness";

function parse(value: unknown) {
  if (typeof value !== "string") return value;
  try { return JSON.parse(value); } catch { return value; }
}

function documentFor(app: McpApp) {
  if (app.resourceUri === "ui://native/render-math") {
    const styles = `<style>html,body{background:transparent!important;color:inherit!important}
      body{margin:0;padding:1rem;line-height:1.5;white-space:pre-wrap}math{color:inherit!important}</style>
      <script>addEventListener('load',()=>parent.postMessage({jsonrpc:'2.0',
        method:'ui/notifications/size-changed',params:{height:document.body.scrollHeight}},'*'))</script>`;
    return app.content.includes("</head>") ? app.content.replace("</head>", styles + "</head>") : styles + app.content;
  }
  if (app.resourceUri === "ui://cesium-map/mcp-app.html") {
    // Cesium 1.123 worker imports and the nested InfoBox fail in sandboxed srcdoc.
    return app.content.replace(/new Cesium\.Viewer\(["']cesiumContainer["'],\s*\{/, `new ((() => {
      const terrain = Cesium.HeightmapTerrainData.prototype;
      if (Cesium.VERSION === '1.123' && terrain._createMeshSync) {
        terrain.createMesh = async function(options) { return this._createMeshSync(options); };
      }
      return Cesium.Viewer;
    })())('cesiumContainer',{infoBox:false,`);
  }
  return app.content;
}

export default function AssistantApp({ app }: { app: McpApp }) {
  const frame = useRef<HTMLIFrameElement>(null);
  const math = app.resourceUri === "ui://native/render-math";
  const [height, setHeight] = useState(math ? 96 : 400);
  const srcDoc = useMemo(() => documentFor(app), [app.content, app.resourceUri]);

  useLayoutEffect(() => {
    const target = frame.current?.contentWindow;
    if (!target) return;
    let active = true;
    const send = (payload: object) => {
      // Sandboxed srcdoc has an opaque origin. Only address this frame.
      if (active) target.postMessage({ jsonrpc: "2.0", ...payload }, "*");
    };
    const hostContext = () => ({
      platform: "web", displayMode: "inline",
      theme: document.documentElement.classList.contains("dark") ? "dark" : "light",
    });
    const observer = new MutationObserver(() => send({
      method: "ui/notifications/host-context-changed", params: hostContext(),
    }));
    observer.observe(document.documentElement, { attributes: true, attributeFilter: ["class"] });

    async function receive(event: MessageEvent) {
      if (event.source !== target || event.data?.jsonrpc !== "2.0") return;
      const { method, id, params } = event.data;
      if (typeof method !== "string") return;
      const reply = (result: unknown = {}) => {
        if (id != null) send({ id, result });
      };
      const server = { user: app.user, mcpName: app.mcpName };
      try {
        switch (method) {
          case "initialize":
          case "ui/initialize":
            return reply({
              protocolVersion: params?.protocolVersion === "2026-01-26" ? "2026-01-26" : "2025-11-25",
              hostInfo: { name: "harnness", version: "0.1.0" },
              hostCapabilities: { serverTools: {}, openLinks: {}, downloadFile: {} },
              hostContext: hostContext(),
            });
          case "ui/notifications/initialized": {
            send({ method: "ui/notifications/tool-input", params: { arguments: parse(app.toolInput) ?? {} } });
            if (app.toolResult == null) return;
            const result = parse(app.toolResult);
            const content = Array.isArray(result) && result.every(item => typeof item?.type === "string")
              ? result : [{ type: "text", text: typeof result === "string" ? result : JSON.stringify(result) }];
            send({ method: "ui/notifications/tool-result", params: Array.isArray(result?.content) ? result : { content } });
            return;
          }
          case "ui/notifications/size-changed": {
            const next = Number(params?.height);
            if (Number.isFinite(next) && next > 0) setHeight(Math.min(900, Math.max(96, next)));
            return;
          }
          case "tools/list":
            return reply({ tools: await harnness.client.get("/mcp-apps/tools/list", server) });
          case "tools/call":
            if (typeof params?.name !== "string" || !params.name) throw new Error("Missing tool name");
            return reply(await harnness.client.post("/mcp-apps/tools/call", {
              ...server, lab_id: app.labId, toolName: params.name, arguments: params.arguments ?? {},
            }));
          case "ui/request-display-mode":
            return reply({ mode: "inline" });
          case "ui/open-link": {
            const url = new URL(params?.url);
            if (!["http:", "https:"].includes(url.protocol)) throw new Error("Unsupported URL");
            window.open(url.href, "_blank", "noopener,noreferrer");
            return reply();
          }
          case "ui/download-file": {
            const resource = params?.contents?.[0]?.resource;
            if (!resource) throw new Error("Missing download content");
            const bytes = resource.blob ? Uint8Array.from(atob(resource.blob), c => c.charCodeAt(0))
              : new TextEncoder().encode(resource.text ?? "");
            const link = document.createElement("a");
            link.download = resource.uri?.split("/").pop() || "download";
            link.href = URL.createObjectURL(new Blob([bytes], { type: resource.mimeType || "application/octet-stream" }));
            link.click();
            window.setTimeout(() => URL.revokeObjectURL(link.href), 1000);
            return reply();
          }
          case "ping":
          case "ui/update-model-context":
          case "ui/message":
            return reply();
          default:
            if (id != null) send({ id, error: { code: -32601, message: "Unsupported method" } });
        }
      } catch (error) {
        if (id != null) send({ id, error: { code: -32000, message: error instanceof Error ? error.message : "Request failed" } });
      }
    }

    window.addEventListener("message", receive);
    return () => {
      active = false;
      observer.disconnect();
      window.removeEventListener("message", receive);
    };
  }, [app.user, app.mcpName, app.labId, app.toolInput, app.toolResult]);

  return (
    <iframe ref={frame} title={`MCP App: ${app.toolName || app.resourceUri}`}
      srcDoc={srcDoc} sandbox="allow-scripts allow-forms allow-pointer-lock"
      allow="fullscreen" referrerPolicy="no-referrer" style={{ height }}
      className="my-3 block w-full rounded-2xl border-0 scheme-light dark:scheme-dark" />
  );
}
