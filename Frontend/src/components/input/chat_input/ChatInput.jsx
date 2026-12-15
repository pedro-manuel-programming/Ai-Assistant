import { useRef, useState } from "react";
import { LuArrowUp, LuLoaderCircle, LuPlus, LuX } from "react-icons/lu";

export default function ChatInput({
  disabled = false,
  onSend,
  leading,
  children,
}) {
  const [value, setValue] = useState("");
  const [files, setFiles] = useState([]);
  const [canScroll, setCanScroll] = useState(false);
  const textareaRef = useRef(null);
  const fileInputRef = useRef(null);

  const addFiles = (selectedFiles) => {
    setFiles((current) => [
      ...current,
      ...selectedFiles.filter(
        (file) =>
          !current.some(
            (existing) =>
              existing.name === file.name && existing.size === file.size,
          ),
      ),
    ]);
  };

  const submit = (event) => {
    event.preventDefault();
    const message = value.trim();
    if (!message || disabled) return;
    onSend?.(message, files);
    setValue("");
    setFiles([]);
    setCanScroll(false);
    if (textareaRef.current) textareaRef.current.style.height = "40px";
  };

  return (
    <form
      onSubmit={submit}
      onDragOver={(event) => event.preventDefault()}
      onDrop={(event) => {
        event.preventDefault();
        addFiles([...event.dataTransfer.files]);
      }}
      className="chat-input flex flex-col gap-1 rounded-2xl border border-[var(--color-border)] bg-[var(--color-surface)] p-2 shadow-lg"
    >
      {files.length > 0 && (
        <div className="flex max-h-12 flex-wrap gap-1 overflow-y-auto px-2 pt-1">
          {files.map((file) => (
            <span
              key={`${file.name}-${file.size}`}
              className="chat-message-enter flex max-w-52 items-center gap-1 rounded-md bg-[var(--color-surface-elevated)] px-2 py-1 text-xs text-[var(--color-text-muted)]"
            >
              <span className="truncate">{file.name}</span>
              <button
                type="button"
                onClick={() =>
                  setFiles((current) =>
                    current.filter((candidate) => candidate !== file),
                  )
                }
                aria-label={`Remove ${file.name}`}
                className="shrink-0 hover:text-[var(--color-text)]"
              >
                <LuX className="h-3 w-3" aria-hidden="true" />
              </button>
            </span>
          ))}
        </div>
      )}
      <textarea
        ref={textareaRef}
        value={value}
        onChange={(event) => {
          event.target.style.height = "40px";
          event.target.style.height = `${Math.min(event.target.scrollHeight, 160)}px`;
          setCanScroll(event.target.scrollHeight > 160);
          setValue(event.target.value);
        }}
        onKeyDown={(event) => {
          if (event.key === "Enter" && !event.shiftKey) {
            event.preventDefault();
            submit(event);
          }
        }}
        placeholder="Message Harnness..."
        rows={1}
        disabled={disabled}
        className={`block max-h-40 min-h-10 w-full flex-none resize-none overflow-x-hidden overflow-y-auto break-words bg-transparent px-2 py-2 text-sm text-[var(--color-text)] outline-none placeholder:text-[var(--color-text-muted)] disabled:opacity-50 ${canScroll ? "chat-input-fade" : ""}`}
      />
      <div className="flex shrink-0 items-center justify-between border-t border-[var(--color-border)] pt-2">
        <div className="flex items-center gap-1">
          <input
            ref={fileInputRef}
            type="file"
            multiple
            className="hidden"
            onChange={(event) => addFiles([...event.target.files])}
          />
          <button
            type="button"
            onClick={() => fileInputRef.current?.click()}
            aria-label="Add attachments"
            className="grid h-9 w-9 place-items-center rounded-xl text-[var(--color-text-muted)] transition-colors hover:bg-[var(--color-surface-hover)] hover:text-[var(--color-text)]"
          >
            <LuPlus className="h-5 w-5" aria-hidden="true" />
          </button>
          {leading}
        </div>
        <div className="flex items-center gap-1">
          {children}
          <button
            type="submit"
            disabled={disabled || !value.trim()}
            aria-label="Send message"
            className="grid h-9 w-9 shrink-0 place-items-center rounded-xl p-0 bg-[var(--color-accent)] text-[var(--color-on-accent)] transition-all hover:bg-[var(--color-accent-hover)] active:scale-95 disabled:cursor-not-allowed disabled:opacity-40"
          >
            {disabled ? (
              <LuLoaderCircle
                className="h-4 w-4 animate-spin"
                aria-hidden="true"
              />
            ) : (
              <LuArrowUp className="h-4 w-4" aria-hidden="true" />
            )}
          </button>
        </div>
      </div>
    </form>
  );
}
