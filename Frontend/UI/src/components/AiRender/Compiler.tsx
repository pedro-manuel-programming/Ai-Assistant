import { lazy, Suspense, type ReactNode } from "react";
import ImageRender from "./ImageRender/ImageRender";
import ImageGallery from "./ImageRender/ImageGallery";
import VideoRender from "./VideoRender/VideoRender";

const ReactRender = lazy(() => import("./ReactRender/ReactRender"));

interface CompilerProps {
  response: string;
  renderMarkdown: (content: string) => ReactNode;
}

const renderSyntax = /<ai-render-(img|video)\s+url="([^"]*)"\s*\/>/g;
const markdownImageSyntax = /!\[[^\]]*\]\(([^)\s]+)(?:\s+[^)]*)?\)/g;
const arcpJsonSyntax = /<arcp\b[^>]*\bcomponentName\s*=\s*["']([^"']+)["'][^>]*>([\s\S]*?)<arcp\s*\/>/gi;
const legacyMediaSyntax = /\[arcp:\/\/(image|video)\/[^@\]]+@([^\]]+)\]/gi;
const malformedArcpSyntax = /\[ARCPtag\s+type="(image|img|video)"\s+url="([^"]+)"\][\s\S]*?\[\/ARCPtag\]/g;
const arcpComponentSyntax = /<arcp\b[^>]*\btype="(image|img|video)"[^>]*\bsrc="([^"]+)"[^>]*\/?>/gi;
const arcpReactSyntax = /(<arcp\b(?=[^>]*\btype\s*=\s*["']react["'])[^>]*>)([\s\S]*?)<\/arcp>/gi;

function reactPreviewFallback(height: number) {
  const safeHeight = Number.isFinite(height) ? Math.min(100, Math.max(1, height)) : 60;
  return <div className="my-3 w-full animate-pulse rounded-2xl bg-muted" style={{ aspectRatio: `100 / ${safeHeight}` }} aria-label="Loading interactive preview" />;
}

function arcpAttribute(tag: string, name: string, fallback: string) {
  const match = tag.match(new RegExp(`\\b${name}\\s*=\\s*(?:"([^"]*)"|'([^']*)'|\\{([^}]*)\\}|([^\\s>]+))`, "i"));
  return match?.slice(1).find(Boolean)?.trim() || fallback;
}

function renderArcpComponent(componentName: string, properties: Record<string, unknown>, key: string) {
  const name = componentName.trim().toLowerCase();
  if (name === "image" && Array.isArray(properties.images)) {
    const images = properties.images
      .filter((item): item is { url: string; title?: string; source?: string } => typeof item === "object" && item !== null && typeof (item as { url?: unknown }).url === "string")
      .map(item => ({ url: item.url, title: typeof item.title === "string" ? item.title : undefined, source: typeof item.source === "string" ? item.source : undefined }));
    if (images.length > 1) return <ImageGallery key={key} images={images} />;
    if (images.length === 1) return <ImageRender key={key} url={images[0].url} title={images[0].title} source={images[0].source} expandable />;
  }
  if (name === "image" && Array.isArray(properties.urls)) {
    const urls = properties.urls.filter((url): url is string => typeof url === "string" && url.trim().length > 0);
    if (urls.length > 1) return <ImageGallery key={key} images={urls.map(url => ({ url }))} />;
    if (urls.length === 1) return <ImageRender key={key} url={urls[0]} expandable />;
  }
  if (name === "image") return <ImageRender key={key} url={String(properties.url || "")} expandable />;
  if (name === "video") return <VideoRender key={key} url={String(properties.url || "")} />;
  if (name === "react") {
    return (
      <Suspense key={key} fallback={reactPreviewFallback(Number.parseFloat(String(properties.height ?? 60)))}>
        <ReactRender
          reactOn={properties.reactOn === true}
          jsOn={properties.jsOn === true}
          width={Number.parseFloat(String(properties.width ?? 100))}
          height={Number.parseFloat(String(properties.height ?? 60))}
          code={String(properties.code || "")}
        />
      </Suspense>
    );
  }
  return <p key={key} role="status">Unsupported ARCP component: {componentName}</p>;
}

export default function Compiler({ response, renderMarkdown }: CompilerProps) {
  const rendered: ReactNode[] = [];

  // Normalize legacy media only outside React blocks. JSX may contain the same syntax as text.
  function appendContent(text: string) {
    const content = text
      .replace(markdownImageSyntax, '<ai-render-img url="$1"/>')
      .replace(legacyMediaSyntax, (_match, type: string, url: string) => `<ai-render-${type === "video" ? "video" : "img"} url="${url}"/>`)
      .replace(malformedArcpSyntax, (_match, type: string, url: string) => `<ai-render-${type === "video" ? "video" : "img"} url="${url}"/>`)
      .replace(arcpComponentSyntax, (_match, type: string, url: string) => `<ai-render-${type.toLowerCase() === "video" ? "video" : "img"} url="${url}"/>`);
    let start = 0;
    for (const match of content.matchAll(renderSyntax)) {
      if (match.index > start) rendered.push(<span key={rendered.length}>{renderMarkdown(content.slice(start, match.index))}</span>);
      rendered.push(match[1] === "video"
        ? <VideoRender key={rendered.length} url={match[2]} />
        : <ImageRender key={rendered.length} url={match[2]} expandable />);
      start = match.index + match[0].length;
    }
    if (start < content.length) rendered.push(<span key={rendered.length}>{renderMarkdown(content.slice(start))}</span>);
  }

  let cursor = 0;
  for (const match of response.matchAll(arcpJsonSyntax)) {
    appendContent(response.slice(cursor, match.index));
    const [, componentName, rawProperties] = match;
    try {
      rendered.push(
        renderArcpComponent(componentName, JSON.parse(rawProperties.trim()) as Record<string, unknown>, `arcp-${match.index}`),
      );
    } catch {
      rendered.push(<p key={`arcp-error-${match.index}`} role="status">Invalid ARCP JSON properties.</p>);
    }
    cursor = match.index + match[0].length;
  }
  if (cursor === 0) {
    for (const match of response.matchAll(arcpReactSyntax)) {
      appendContent(response.slice(cursor, match.index));
      const [, tag, code] = match;
      rendered.push(
        <Suspense key={`legacy-react-${match.index}`} fallback={reactPreviewFallback(Number.parseFloat(arcpAttribute(tag, "height", "60")))}>
          <ReactRender
            reactOn={arcpAttribute(tag, "reactOn", "false").toLowerCase() === "true"}
            jsOn={arcpAttribute(tag, "jsOn", "false").toLowerCase() === "true"}
            width={Number.parseFloat(arcpAttribute(tag, "width", "100"))}
            height={Number.parseFloat(arcpAttribute(tag, "height", "60"))}
            code={code}
          />
        </Suspense>,
      );
      cursor = match.index + match[0].length;
    }
  }
  appendContent(response.slice(cursor));
  return <>{rendered}</>;
}
