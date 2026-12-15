import { useEffect, useState } from "react";

export default function ChatImage({ api, src, alt, title }) {
  const [image, setImage] = useState(null);
  const base = new URL(api.client.baseUrl);
  const url = src && URL.canParse(src, base) ? new URL(src, base) : null;
  const path = url?.origin === base.origin && /^\/users\/\d+\/profile-settings\/\d+\/files\/[^/]+$/.test(url.pathname)
    ? url.pathname
    : null;

  useEffect(() => {
    if (!path) return;
    const controller = new AbortController();
    let objectUrl;
    async function load() {
      const response = await api.client.send(path, { signal: controller.signal, redirect: "error" });
      if (!response.ok) throw new Error("Image unavailable");
      const blob = await response.blob();
      if (controller.signal.aborted) return;
      objectUrl = URL.createObjectURL(blob);
      setImage({ path, src: objectUrl });
    }
    load().catch(() => {
      if (!controller.signal.aborted) setImage({ path, src: null });
    });
    return () => {
      controller.abort();
      if (objectUrl) URL.revokeObjectURL(objectUrl);
    };
  }, [api, path]);

  if (path && image?.path !== path) return <span role="status">Loading image...</span>;
  const source = path ? image.src : src;
  if (!source) return <span>{alt || "Image"} (unavailable)</span>;
  return <img src={source} alt={alt} title={title} className="max-h-[32rem] max-w-full rounded-xl border border-[var(--color-border)] object-contain" />;
}
