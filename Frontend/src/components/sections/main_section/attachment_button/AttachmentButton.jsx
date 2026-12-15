import {
  LuDownload,
  LuFile,
  LuFileImage,
  LuFileSpreadsheet,
  LuFileText,
} from "react-icons/lu";

function attachmentIcon(reference) {
  const extension = reference.split(".").pop()?.toLowerCase();
  if (["png", "jpg", "jpeg", "gif", "webp", "svg"].includes(extension))
    return LuFileImage;
  if (["csv", "xls", "xlsx"].includes(extension)) return LuFileSpreadsheet;
  if (["txt", "md", "pdf", "doc", "docx"].includes(extension))
    return LuFileText;
  return LuFile;
}

export default function AttachmentButton({ attachment, onDownload }) {
  const Icon = attachmentIcon(attachment.reference);
  return (
    <button
      type="button"
      onClick={() => onDownload(attachment)}
      disabled={!attachment.path}
      className="flex max-w-56 items-center gap-2 rounded-lg bg-[var(--color-surface-elevated)] px-2 py-1 text-left text-xs text-[var(--color-text-muted)] hover:text-[var(--color-text)] disabled:cursor-not-allowed disabled:opacity-60"
    >
      <Icon
        className="h-4 w-4 shrink-0 text-[var(--color-accent)]"
        aria-hidden="true"
      />
      <span className="min-w-0 flex-1 truncate">{attachment.reference}</span>
      {attachment.path && (
        <LuDownload className="h-3.5 w-3.5 shrink-0" aria-hidden="true" />
      )}
    </button>
  );
}
