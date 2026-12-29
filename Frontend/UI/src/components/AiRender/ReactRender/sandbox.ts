import React from "react";
import * as ReactDOM from "react-dom/client";
import { transform } from "sucrase";

// This entry runs only inside the opaque-origin preview, never in the chat page.
const errorBox = document.getElementById("error")!;

function showError(error: unknown) {
  errorBox.textContent = error instanceof Error ? error.message : String(error);
}

window.addEventListener("error", event => showError(event.error ?? event.message));
window.addEventListener("unhandledrejection", event => showError(event.reason));

try {
  const { code, reactOn }: { code: string; reactOn: boolean } = JSON.parse(document.getElementById("source")!.textContent!);
  const source = code
    .trim()
    .replace(/^```(?:jsx?|javascript|tsx?|typescript)?\s*\n([\s\S]*?)\n```$/i, "$1")
    .replace(/(\d+)\.\s+(\d+)/g, "$1.$2")
    .replace(/\?\.\s+/g, "?.");
  const compiled = transform(source, {
    transforms: reactOn ? ["jsx", "typescript", "imports"] : ["imports"],
    jsxRuntime: "classic",
    production: true,
  });

  // Resolve compiled imports against this frame's React instance, not the host's modules.
  if (reactOn) Object.assign(window, { React, ReactDOM });
  Object.assign(window, {
    exports: {},
    require(name: string) {
      if (reactOn && name === "react") return React;
      if (reactOn && (name === "react-dom" || name === "react-dom/client")) return ReactDOM;
      throw new Error(`Module "${name}" is not available in this preview.`);
    },
  });

  const script = document.createElement("script");
  script.textContent = compiled.code;
  document.body.append(script);
} catch (error) {
  showError(error);
}
