import { useState } from "react";
import AttachmentButton from "../attachment_button/AttachmentButton.jsx";

export default function AttachmentList({ attachments }) {
  const [open, setOpen] = useState(false);
  const visible = attachments.slice(0, 2);
  const download = (attachment) => {
    if (!attachment.path) return;
    const link = document.createElement("a");
    link.href = attachment.path;
    link.download = attachment.reference;
    link.target = "_blank";
    link.rel = "noreferrer";
    link.click();
  };
  return (
    <div className="relative flex flex-wrap justify-end gap-1">
      {visible.map((attachment) => (
        <AttachmentButton
          key={attachment.reference}
          attachment={attachment}
          onDownload={download}
        />
      ))}
      {attachments.length > 2 && (
        <button
          type="button"
          onClick={() => setOpen((value) => !value)}
          className="rounded-lg bg-[var(--color-surface-elevated)] px-2 py-1 text-xs text-[var(--color-text-muted)] hover:text-[var(--color-text)]"
        >
          +{attachments.length - 2} more
        </button>
      )}
      {open && (
        <div className="absolute right-0 top-full z-30 mt-2 grid w-64 gap-1 rounded-xl border border-[var(--color-border)] bg-[var(--color-surface)] p-2 shadow-xl">
          {attachments.map((attachment) => (
            <AttachmentButton
              key={attachment.reference}
              attachment={attachment}
              onDownload={download}
            />
          ))}
        </div>
      )}
    </div>
  );
}
