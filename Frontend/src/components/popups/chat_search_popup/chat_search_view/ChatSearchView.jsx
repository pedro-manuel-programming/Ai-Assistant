export default function ChatSearchView({
  query,
  chats,
  onQueryChange,
  onSelectChat,
  onClose,
}) {
  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center bg-[var(--color-overlay)] p-4"
      onMouseDown={(event) => event.target === event.currentTarget && onClose()}
    >
      <div
        className="wave-popup grid w-full max-w-xl gap-3 rounded-2xl border border-[var(--color-border)] bg-[var(--color-surface)] p-4 shadow-2xl"
        onMouseDown={(event) => event.stopPropagation()}
      >
        <div className="flex items-center gap-2">
          <input
            autoFocus
            value={query}
            onChange={(event) => onQueryChange(event.target.value)}
            placeholder="Search chats"
            className="w-full rounded-lg border border-[var(--color-border)] bg-[var(--color-surface-elevated)] p-2 text-sm text-[var(--color-text)] outline-none focus:border-[var(--color-accent)]"
          />
          <button
            type="button"
            onClick={onClose}
            aria-label="Close chat search"
            className="px-2 text-[var(--color-text-muted)] hover:text-[var(--color-text)]"
          >
            ×
          </button>
        </div>
        <div className="grid max-h-80 gap-1 overflow-y-auto">
          {chats.map((chat) => (
            <button
              key={chat.id}
              type="button"
              onClick={() => onSelectChat(chat)}
              className="rounded-lg px-3 py-2 text-left text-sm text-[var(--color-text)] transition-colors hover:bg-[var(--color-surface-hover)]"
            >
              {chat.name}
            </button>
          ))}
          {!chats.length && <p className="empty-state">No matching chats.</p>}
        </div>
      </div>
    </div>
  );
}
