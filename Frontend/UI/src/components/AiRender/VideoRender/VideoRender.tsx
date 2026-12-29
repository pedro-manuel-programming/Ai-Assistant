import { useEffect, useState } from "react";
import { harnness } from "@/logic/harnness";

function embedUrl(value: string) {
  try {
    const target = new URL(value);
    if (target.hostname === "youtu.be") {
      const id = target.pathname.slice(1);
      return id ? `https://www.youtube.com/embed/${id}` : "";
    }
    if (target.hostname.endsWith("youtube.com")) {
      const id = target.searchParams.get("v") || target.pathname.match(/^\/(?:embed|shorts)\/([^/]+)/)?.[1];
      return id ? `https://www.youtube.com/embed/${id}` : "";
    }
    if (target.hostname.endsWith("vimeo.com")) {
      const id = target.pathname.match(/\/(\d+)(?:$|\/)/)?.[1];
      return id ? `https://player.vimeo.com/video/${id}` : "";
    }
  } catch {
    return "";
  }
  return "";
}

export default function VideoRender({ url }: { url: string }) {
  const embeddedSource = embedUrl(url);
  const [source, setSource] = useState("");
  const [failed, setFailed] = useState(false);

  useEffect(() => {
    let cancelled = false;
    let objectUrl = "";
    setSource("");
    setFailed(false);

    const loadVideo = async () => {
      try {
        const target = new URL(url, globalThis.location.href);
        const apiOrigin = new URL(import.meta.env.VITE_API_URL || "http://localhost:8081").origin;
        if (embeddedSource || target.origin !== apiOrigin) {
          setSource(target.toString());
          return;
        }
        const token = harnness.client.getAccessToken();
        const response = await fetch(target, { headers: token ? { Authorization: `Bearer ${token}` } : undefined });
        if (!response.ok) throw new Error(`Video request failed: ${response.status}`);
        objectUrl = URL.createObjectURL(await response.blob());
        if (cancelled) URL.revokeObjectURL(objectUrl);
        else setSource(objectUrl);
      } catch (error) {
        if (!cancelled) {
          console.error("[AiRender VideoRender] unable to load video:", error);
          setFailed(true);
        }
      }
    };

    if (url) void loadVideo();
    return () => {
      cancelled = true;
      if (objectUrl) URL.revokeObjectURL(objectUrl);
    };
  }, [url, embeddedSource]);

  if (failed) return <p className="my-3 text-sm text-destructive">Unable to load rendered video.</p>;
  if (!source) return <div className="my-3 aspect-video w-full animate-pulse rounded-2xl bg-muted" aria-label="Loading rendered video" />;
  if (embeddedSource) return <iframe src={embeddedSource} title="AI rendered video" allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture" allowFullScreen className="my-3 aspect-video w-full rounded-2xl border border-[#e6dfd2] bg-black shadow-sm" />;
  return <video controls playsInline className="my-3 aspect-video max-h-[32rem] w-full rounded-2xl border border-[#e6dfd2] bg-black object-contain shadow-sm"><source src={source} /></video>;
}
