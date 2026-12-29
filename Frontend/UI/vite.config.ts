import path from "node:path";
import react from "@vitejs/plugin-react";
import tailwindcss from "@tailwindcss/vite";
import { build } from "esbuild";
import { defineConfig, normalizePath } from "vite";

const sandbox = normalizePath(path.resolve(import.meta.dirname, "src/components/AiRender/ReactRender/sandbox.ts"));

export default defineConfig({
  plugins: [
    react(),
    tailwindcss(),
    {
      name: "arcp-sandbox",
      // A sandboxed srcdoc has an opaque origin. Give it a self-contained classic script.
      async load(id) {
        if (id !== `${sandbox}?sandbox`) return;
        this.addWatchFile(sandbox);
        const { outputFiles } = await build({
          entryPoints: [sandbox], bundle: true, format: "iife", minify: true, write: false,
        });
        return `export default ${JSON.stringify(outputFiles[0].text)};`;
      },
    },
  ],
  resolve: {
    alias: {
      "@": path.resolve(import.meta.dirname, "./src"),
    },
  },
});
