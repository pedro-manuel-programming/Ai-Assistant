import { useMemo } from "react";
import runtime from "./sandbox.ts?sandbox";

interface ReactRenderProps {
  code: string;
  reactOn: boolean;
  jsOn: boolean;
  width: number;
  height: number;
}

function clampPercent(value: number, fallback: number) {
  return Number.isFinite(value) ? Math.min(100, Math.max(1, value)) : fallback;
}

export default function ReactRender({ code, reactOn, jsOn, width, height }: ReactRenderProps) {
  const srcDoc = useMemo(() => {
    if (!jsOn) return "";
    // Keep generated code inert during HTML parsing, even if it contains </script>.
    const source = JSON.stringify({ code, reactOn }).replace(/</g, "\\u003c");
    return `<!doctype html>
      <meta charset="utf-8">
      <meta http-equiv="Content-Security-Policy" content="default-src 'none'; script-src 'unsafe-inline'; style-src 'unsafe-inline'; img-src data: blob:; font-src data:; base-uri 'none'; form-action 'none'">
      <style>
        html,body,#root { margin:0; height:100%; font-family:system-ui,sans-serif }
        #error { background:white; color:#b42318; white-space:pre-wrap; padding:1rem; position:absolute; inset:0; margin:0; overflow:auto }
        #error:empty { display:none }
      </style>
      <div id="root"></div><pre id="error" role="alert"></pre>
      <script type="application/json" id="source">${source}</script>
      <script>${runtime}</script>`;
  }, [code, jsOn, reactOn]);

  return (
    <div
      className="relative my-3 overflow-hidden rounded-2xl border border-[#e6dfd2] bg-white shadow-sm"
      style={{ width: `${clampPercent(width, 100)}%`, aspectRatio: `100 / ${clampPercent(height, 60)}` }}
    >
      {jsOn ? (
        <iframe
          title="AI rendered React code"
          srcDoc={srcDoc}
          sandbox="allow-scripts allow-forms"
          referrerPolicy="no-referrer"
          className="absolute inset-0 size-full border-0"
        />
      ) : (
        <pre className="absolute inset-0 m-0 overflow-auto">{code}</pre>
      )}
    </div>
  );
}
