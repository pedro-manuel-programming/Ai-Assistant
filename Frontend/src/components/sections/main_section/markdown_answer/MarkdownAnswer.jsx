import ReactMarkdown from "react-markdown";
import { useCallback } from "react";
import ChatImage from "../assistant_media/ChatImage.jsx";
import remarkGfm from "remark-gfm";

function formatBackendErrors(content) {
  return content
    .replace(/Tool execution (?:denied|was not allowed):\s*[\s\S]*$/i, "")
    .replaceAll("__", " ");
}

export default function MarkdownAnswer({ content, api }) {
  // Keep the image mounted as additional Markdown chunks arrive.
  const renderImage = useCallback(({ src, alt, title }) => (
    <ChatImage api={api} src={src} alt={alt} title={title} />
  ), [api]);
  return (
    <div className="markdown-answer px-1 py-2 text-[var(--color-text)]">
      <ReactMarkdown remarkPlugins={[remarkGfm]} components={{ img: renderImage }}>
        {formatBackendErrors(content)}
      </ReactMarkdown>
    </div>
  );
}
