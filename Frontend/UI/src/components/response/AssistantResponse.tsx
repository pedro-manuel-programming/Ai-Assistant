import ReactMarkdown, { type Components } from "react-markdown";
import { memo } from "react";
import remarkGfm from "remark-gfm";
import type { McpApp } from "@harnness/sdk-vite-jsx";
import AssistantApp from "./AssistantApp";
import Compiler from "@/components/AiRender/Compiler";
import ImageRender from "@/components/AiRender/ImageRender/ImageRender";
import VideoRender from "@/components/AiRender/VideoRender/VideoRender";

interface AssistantResponseProps {
  response: string;
  isResponding: boolean;
  apps?: McpApp[];
  media?: Array<{ mediaType?: string; url?: string; data?: string; name?: string }>;
}

const markdownComponents: Components = {
      h1: ({ children }) => <h1 className="mb-3 text-xl font-semibold text-[#3f345f]">{children}</h1>,
      h2: ({ children }) => <h2 className="mb-2 mt-4 text-lg font-semibold text-[#3f345f]">{children}</h2>,
      h3: ({ children }) => <h3 className="mb-2 mt-3 font-semibold text-[#3f345f]">{children}</h3>,
      p: ({ children }) => <p className="mb-4 last:mb-0">{children}</p>,
      ul: ({ children }) => <ul className="mb-3 list-disc space-y-1 pl-5">{children}</ul>,
      ol: ({ children }) => <ol className="mb-3 list-decimal space-y-1 pl-5">{children}</ol>,
      li: ({ children }) => <li className="pl-1">{children}</li>,
      a: ({ children, href }) => <a href={href} target="_blank" rel="noreferrer" className="text-[#6f5fa8] underline decoration-[#b8a9ec] underline-offset-2 hover:text-[#4b3f72]">{children}</a>,
      img: ({ src, alt }) => src ? <img src={src} alt={alt || "Search result"} className="my-3 max-h-[32rem] max-w-full rounded-2xl border border-[#e6dfd2] object-contain shadow-sm" /> : null,
      blockquote: ({ children }) => <blockquote className="my-3 border-l-2 border-[#b8a9ec] pl-3 italic text-[#665b50]">{children}</blockquote>,
      code: ({ children, className }) => className ? <code className="block overflow-x-auto rounded-xl bg-[#f2efff] p-3 font-mono text-xs text-[#4b3f72]">{children}</code> : <code className="rounded bg-[#f2efff] px-1 py-0.5 font-mono text-xs text-[#4b3f72]">{children}</code>,
      pre: ({ children }) => <pre className="my-3 overflow-x-auto">{children}</pre>,
      table: ({ children }) => <div className="my-3 overflow-x-auto"><table className="w-full border-collapse text-left text-xs">{children}</table></div>,
      th: ({ children }) => <th className="border border-[#e6dfd2] bg-[#faf8f4] px-3 py-2 font-semibold">{children}</th>,
      td: ({ children }) => <td className="border border-[#e6dfd2] px-3 py-2">{children}</td>,
      hr: () => <hr className="my-4 border-[#e6dfd2]" />,
};

const renderMarkdown = (content: string) => (
  <ReactMarkdown remarkPlugins={[remarkGfm]} components={markdownComponents}>{content}</ReactMarkdown>
);

function AssistantResponse({ response, isResponding, apps = [], media = [] }: AssistantResponseProps) {
  const unrenderedMedia = media.filter(item => item.url && !response.includes(item.url));
  return (
    <div className="assistant-copy mb-3 w-full min-w-0 text-[15px] leading-7 text-foreground sm:text-base">
      {response ? <Compiler response={response} renderMarkdown={renderMarkdown} /> : (isResponding && !apps.length ? "Thinking..." : "")}
      {unrenderedMedia.map((item, index) => item.mediaType?.startsWith("video")
        ? <VideoRender key={`media-video-${index}`} url={item.url!} />
        : <ImageRender key={`media-image-${index}`} url={item.url!} expandable />)}
      {apps.map((app, index) => app?.content && <AssistantApp key={`${app.resourceUri}-${index}`} app={app} />)}
    </div>
  );
}

export default memo(AssistantResponse, (previous, next) =>
  previous.response === next.response
  && previous.isResponding === next.isResponding
  && previous.apps === next.apps
  && previous.media === next.media,
);
