export default function ErrorNotification({ message, closing, onClose }) {
  return (
    <div
      role="alert"
      className={`toast fixed right-5 top-5 z-40 flex max-w-sm items-start gap-3 rounded-xl border border-[var(--color-danger)]/30 bg-[var(--color-surface-elevated)] px-4 py-3 text-sm text-[var(--color-danger)] shadow-xl ${closing ? "toast-closing" : ""}`}
    >
      <span className="flex-1">{message}</span>
      <button
        type="button"
        onClick={onClose}
        aria-label="Close notification"
        className="shrink-0 text-lg leading-none text-[var(--color-text-muted)] hover:text-[var(--color-text)]"
      >
        ×
      </button>
    </div>
  );
}
