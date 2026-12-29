import { useEffect, useState } from "react";
import type { ReactNode } from "react";
import { Maximize2, X } from "lucide-react";
import { harnness } from "@/logic/harnness";

interface ImageRenderProps {
  url: string;
  className?: string;
  borderless?: boolean;
  rounded?: boolean;
  expandable?: boolean;
  title?: string;
  source?: string;
  layout?: "responsive" | "fill";
}

const imageSourceCache = new Map<string, string>();

function cacheImage(url: string, source: string) {
  if (imageSourceCache.size >= 100) {
    const oldest = imageSourceCache.entries().next().value as [string, string] | undefined;
    if (oldest) {
      URL.revokeObjectURL(oldest[1]);
      imageSourceCache.delete(oldest[0]);
    }
  }
  imageSourceCache.set(url, source);
}

export default function ImageRender({ url, className = "", borderless = false, rounded = true, expandable = false, title, source: sourceLink, layout = "responsive" }: ImageRenderProps) {
  const [source, setSource] = useState("");
  const [failed, setFailed] = useState(false);

  useEffect(() => {
    let cancelled = false;
    setSource("");
    setFailed(false);

    const loadImage = async () => {
      try {
        const target = new URL(url, globalThis.location.href);
        const apiOrigin = new URL(import.meta.env.VITE_API_URL || "http://localhost:8081").origin;
        if (target.origin !== apiOrigin) {
          if (!cancelled) setSource(target.toString());
          return;
        }
        const cached = imageSourceCache.get(url);
        if (cached) {
          if (!cancelled) setSource(cached);
          return;
        }
        const token = harnness.client.getAccessToken();
        const response = await fetch(target, {
          headers: token ? { Authorization: `Bearer ${token}` } : undefined,
        });
        if (!response.ok) throw new Error(`Image request failed: ${response.status}`);
        const blob = await response.blob();
        const objectUrl = URL.createObjectURL(blob);
        cacheImage(url, objectUrl);
        if (!cancelled) setSource(objectUrl);
      } catch (error) {
        if (!cancelled) {
          console.error("[AiRender ImageRender] unable to load image:", error);
          setFailed(true);
        }
      }
    };

    if (url) void loadImage();
    return () => {
      cancelled = true;
    };
  }, [url]);

  const frameClass = layout === "fill"
    ? "relative size-full overflow-hidden"
    : "my-3 flex aspect-video w-full items-center justify-center overflow-hidden rounded-2xl bg-muted";
  if (failed) return <p className="my-3 text-sm text-destructive">Unable to load rendered image.</p>;
  if (!source) {
    const loadingFrame = <div className={`${frameClass} animate-pulse`} aria-label="Loading rendered image" />;
    return expandable ? <div className="group relative block w-full">{loadingFrame}</div> : loadingFrame;
  }
  const image = <div className={frameClass}><img loading="lazy" decoding="async" src={source} alt="AI generated content" className={`size-full max-h-[32rem] max-w-full ${rounded ? "rounded-2xl" : ""} ${borderless ? "" : "border border-[#e6dfd2]"} object-contain shadow-sm ${className}`} /></div>;
  const metadata = (title || sourceLink) && (
    <div className="mt-2 flex items-center justify-between gap-3 text-sm text-muted-foreground">
      {title && <span className="min-w-0 truncate" title={title}>{title}</span>}
      {sourceLink && /^https?:\/\//i.test(sourceLink) && <a href={sourceLink} target="_blank" rel="noreferrer" className="shrink-0 rounded-lg px-2 py-1 text-xs text-[#6f5fa8] hover:bg-[#f2efff]">Source</a>}
    </div>
  );
  if (!expandable) return <>{image}{metadata}</>;
  return (
    <ExpandableImage image={image} source={source} />
  );
}

function ExpandableImage({ image, source }: { image: ReactNode; source?: string }) {
  const [expanded, setExpanded] = useState(false);
  return (
    <>
      <div className="group relative block w-full">
        {image}
        <button type="button" onClick={() => setExpanded(true)} className="absolute bottom-5 right-3 grid size-10 place-items-center rounded-xl border border-white/40 bg-black/35 text-white shadow-lg backdrop-blur-md transition hover:scale-105 hover:bg-black/55" aria-label="Expand image" title="Expand image"><Maximize2 className="size-4" /></button>
      </div>
      {expanded && <div className="fixed inset-0 z-[60] grid place-items-center bg-black/85 p-4" role="dialog" aria-modal="true" aria-label="Expanded image">
        <button type="button" onClick={() => setExpanded(false)} className="absolute right-5 top-5 z-10 grid size-10 place-items-center rounded-xl border border-white/40 bg-black/35 text-white shadow-lg backdrop-blur-md transition hover:scale-105 hover:bg-black/55" aria-label="Close expanded image" title="Close"><X className="size-4" /></button>
        <img decoding="async" src={source || ""} alt="Expanded AI content" className="max-h-[90vh] max-w-full object-contain" />
      </div>}
    </>
  );
}
