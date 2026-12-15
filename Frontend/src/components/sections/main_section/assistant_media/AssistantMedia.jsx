import ChatImage from "./ChatImage.jsx";

export default function AssistantMedia({ media = [], api }) {
  return (
    <div className="grid gap-3">
      {media.map((item, index) => {
        const source = item.data || item.url;
        if (!source) return null;
        const key = `${item.mediaType || "media"}-${item.name || index}-${source.slice(0, 24)}`;
        if (item.mediaType?.startsWith("image/")) {
          return (
            <ChatImage
              api={api}
              key={key}
              src={source}
              alt={item.name || "Generated image"}
            />
          );
        }
        if (item.mediaType?.startsWith("audio/")) {
          return <audio key={key} controls src={source} className="w-full" />;
        }
        if (item.mediaType?.startsWith("video/")) {
          return (
            <video
              key={key}
              controls
              src={source}
              className="max-h-[32rem] max-w-full rounded-xl border border-[var(--color-border)]"
            />
          );
        }
        return (
          <a
            key={key}
            href={source}
            download={item.name || true}
            target="_blank"
            rel="noreferrer"
            className="text-sm text-[var(--color-accent)] underline"
          >
            {item.name || "Download generated file"}
          </a>
        );
      })}
    </div>
  );
}
