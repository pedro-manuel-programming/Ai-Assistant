import { useEffect, useState } from "react";
import {
  LuEllipsis,
  LuPencil,
  LuPin,
  LuPinOff,
  LuTrash2,
  LuChartNoAxesColumn,
} from "react-icons/lu";
import UsageChart from "./UsageChart.jsx";

export default function ChatList({ api, userData, localData }) {
  const [currentLab, setCurrentLab] = useState(localData.currentUserLab);
  const [currentChat, setCurrentChat] = useState(localData.currentChat);
  const [visibleCount, setVisibleCount] = useState(5);
  const [menuChatId, setMenuChatId] = useState(null);
  const [renameChatId, setRenameChatId] = useState(null);
  const [renameValue, setRenameValue] = useState("");
  const [deleteChatTarget, setDeleteChatTarget] = useState(null);
  const [usageChat, setUsageChat] = useState(null);
  const [usageData, setUsageData] = useState([]);
  const [usageLoading, setUsageLoading] = useState(false);

  useEffect(
    () =>
      localData.subscribe((data) => {
        setCurrentLab(data.currentUserLab);
        setCurrentChat(data.currentChat);
        setVisibleCount(5);
      }),
    [localData],
  );

  const chats = [...(currentLab?.chats || [])].sort((left, right) => {
    const leftDate = left.createdDate ? Date.parse(left.createdDate) : 0;
    const rightDate = right.createdDate ? Date.parse(right.createdDate) : 0;
    return rightDate - leftDate;
  });
  const pinnedChats = chats.filter((chat) => chat.pinned);
  const recentChats = chats.filter((chat) => !chat.pinned);

  const selectChat = (chat) => {
    localData.changeCurrentChat(chat);
  };

  const saveChats = (chats) => {
    const updatedLab = userData.replaceLabChats(currentLab.id, chats);
    setCurrentLab(updatedLab);
    localData.setCurrentUserLab(updatedLab);
  };

  const updateChat = async (chat, changes) => {
    const updatedChat = await api.chats.update(
      localData.currentUserId,
      currentLab.id,
      chat.id,
      { ...chat, ...changes },
    );
    saveChats(
      (currentLab.chats || []).map((candidate) =>
        candidate.id === chat.id ? updatedChat : candidate,
      ),
    );
    if (currentChat?.id === chat.id) localData.changeCurrentChat(updatedChat);
    setMenuChatId(null);
  };

  const deleteChat = (chat) => {
    setMenuChatId(null);
    setDeleteChatTarget(chat);
  };

  const openUsage = async (chat) => {
    setMenuChatId(null);
    setUsageChat(chat);
    setUsageLoading(true);
    try {
      setUsageData(await api.chats.usage(localData.currentUserId, currentLab.id, chat.id));
    } finally {
      setUsageLoading(false);
    }
  };

  const confirmDeleteChat = async () => {
    const chat = deleteChatTarget;
    if (!chat) return;
    await api.chats.delete(localData.currentUserId, currentLab.id, chat.id);
    saveChats(
      (currentLab.chats || []).filter((candidate) => candidate.id !== chat.id),
    );
    if (currentChat?.id === chat.id) localData.changeCurrentChat(null);
    setDeleteChatTarget(null);
  };

  const beginRename = (chat) => {
    setRenameChatId(chat.id);
    setRenameValue(chat.name);
  };

  const submitRename = async (event) => {
    event.preventDefault();
    const chat = chats.find((candidate) => candidate.id === renameChatId);
    if (!chat || !renameValue.trim()) return;
    await updateChat(chat, { name: renameValue.trim() });
    setRenameChatId(null);
  };

  const renderChat = (chat, index) => (
    <div
      key={chat.id}
      style={{ animationDelay: `${index * 30}ms` }}
      className={`group relative flex items-center animate-[listIn_220ms_ease-out_both] rounded-lg border-l-2 transition-all duration-200 ${currentChat?.id === chat.id ? "border-transparent bg-[var(--color-surface-elevated)] text-[var(--color-text)]" : "border-transparent text-[var(--color-text-muted)] hover:bg-[var(--color-surface-hover)]"}`}
    >
      <button
        type="button"
        onClick={() => selectChat(chat)}
        className={`min-w-0 flex-1 py-2 pl-0 pr-1 text-left hover:text-[var(--color-text)] ${chat.naming ? "animate-pulse text-[var(--color-accent)]" : ""}`}
        aria-label={chat.naming ? `Naming ${chat.name}` : chat.name}
      >
        <span className="block truncate">{chat.name}</span>
      </button>
      <button
        type="button"
        aria-label={`Options for ${chat.name}`}
        onClick={() => setMenuChatId((id) => (id === chat.id ? null : chat.id))}
        className="mr-1 grid h-8 w-8 shrink-0 self-center place-items-center rounded-lg opacity-0 transition-opacity hover:bg-[var(--color-surface-hover)] group-hover:opacity-100"
      >
        <LuEllipsis className="h-4 w-4" aria-hidden="true" />
      </button>
      {menuChatId === chat.id && (
        <div className="absolute bottom-full right-1 z-50 mb-1 grid w-40 gap-1 rounded-xl border border-[var(--color-border)] bg-[var(--color-surface)] p-2 shadow-xl">
          {renameChatId === chat.id ? (
            <form onSubmit={submitRename} className="grid gap-2">
              <input
                autoFocus
                value={renameValue}
                onChange={(event) => setRenameValue(event.target.value)}
                className="w-full rounded-lg border border-[var(--color-border)] bg-[var(--color-surface-elevated)] px-2 py-1 text-xs text-[var(--color-text)]"
              />
              <button
                type="submit"
                className="rounded-lg bg-[var(--color-accent)] px-2 py-1 text-xs text-[var(--color-on-accent)]"
              >
                Save
              </button>
            </form>
          ) : (
            <>
              <button
                type="button"
                onClick={() => beginRename(chat)}
                className="flex items-center gap-2 rounded-lg px-2 py-2 text-left text-xs text-[var(--color-text-muted)] hover:bg-[var(--color-surface-hover)] hover:text-[var(--color-text)]"
              >
                <LuPencil className="h-3.5 w-3.5" />
                Rename
              </button>
              <button
                type="button"
                onClick={() => updateChat(chat, { pinned: !chat.pinned })}
                className="flex items-center gap-2 rounded-lg px-2 py-2 text-left text-xs text-[var(--color-text-muted)] hover:bg-[var(--color-surface-hover)] hover:text-[var(--color-text)]"
              >
                {chat.pinned ? (
                  <LuPinOff className="h-3.5 w-3.5" />
                ) : (
                  <LuPin className="h-3.5 w-3.5" />
                )}
                {chat.pinned ? "Unpin" : "Pin"}
              </button>
              <button
                type="button"
                onClick={() => deleteChat(chat)}
                className="flex items-center gap-2 rounded-lg px-2 py-2 text-left text-xs text-[var(--color-danger)] hover:bg-[var(--color-surface-hover)]"
              >
                <LuTrash2 className="h-3.5 w-3.5" />
                Delete
              </button>
              <button
                type="button"
                onClick={() => void openUsage(chat)}
                className="flex items-center gap-2 rounded-lg px-2 py-2 text-left text-xs text-[var(--color-text-muted)] hover:bg-[var(--color-surface-hover)] hover:text-[var(--color-text)]"
              >
                <LuChartNoAxesColumn className="h-3.5 w-3.5" />
                Usage
              </button>
            </>
          )}
        </div>
      )}
    </div>
  );

  return (
    <section className="chat-list grid gap-2 pl-2 pr-0">
      {!currentLab && <p className="empty-state">Select a lab first.</p>}
      {currentLab && pinnedChats.length > 0 && (
        <>
          <span className="section-label">Pinned</span>
          <div className="grid gap-2">{pinnedChats.map(renderChat)}</div>
        </>
      )}
      {currentLab && (
        <>
          <span
            className={`section-label ${pinnedChats.length > 0 ? "mt-6" : ""}`}
          >
            Recents
          </span>
          <div className="grid gap-2">
            {recentChats.slice(0, visibleCount).map(renderChat)}
          </div>
        </>
      )}
      {currentLab && chats.length === 0 && (
        <p className="empty-state">No chats in this lab.</p>
      )}
      {visibleCount < recentChats.length && (
        <button
          type="button"
          onClick={() => setVisibleCount((count) => count + 10)}
          className="rounded-lg border border-[var(--color-border)] px-3 py-2 text-sm text-[var(--color-text-muted)] transition-all duration-200 hover:border-[var(--color-accent)] hover:text-[var(--color-accent)]"
        >
          Show 10 more
        </button>
      )}
      {visibleCount > 5 && (
        <button
          type="button"
          onClick={() => setVisibleCount(5)}
          className="rounded-lg border border-[var(--color-border)] px-3 py-2 text-sm text-[var(--color-text-muted)] transition-all duration-200 hover:border-[var(--color-accent)] hover:text-[var(--color-accent)]"
        >
          Hide chats
        </button>
      )}
      {deleteChatTarget && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-black/60 p-4"
          onMouseDown={(event) =>
            event.target === event.currentTarget && setDeleteChatTarget(null)
          }
        >
          <div
            className="wave-popup grid w-full max-w-sm gap-4 rounded-2xl border border-[var(--color-border)] bg-[var(--color-surface)] p-5 shadow-2xl"
            onMouseDown={(event) => event.stopPropagation()}
          >
            <div>
              <h2 className="text-base font-semibold text-[var(--color-text)]">
                Delete chat?
              </h2>
              <p className="mt-1 text-sm text-[var(--color-text-muted)]">
                This will permanently delete “{deleteChatTarget.name}”.
              </p>
            </div>
            <div className="flex justify-end gap-2">
              <button
                type="button"
                onClick={() => setDeleteChatTarget(null)}
                className="rounded-lg px-3 py-2 text-sm text-[var(--color-text-muted)] hover:bg-[var(--color-surface-hover)]"
              >
                Cancel
              </button>
              <button
                type="button"
                onClick={() => void confirmDeleteChat()}
                className="rounded-lg bg-[var(--color-danger)] px-3 py-2 text-sm text-[var(--color-on-accent)] hover:opacity-90"
              >
                Delete
              </button>
            </div>
          </div>
        </div>
      )}
      {usageChat && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/60 p-4" onMouseDown={(event) => event.target === event.currentTarget && setUsageChat(null)}>
          <div className="wave-popup grid w-full max-w-4xl gap-4 rounded-2xl border border-[var(--color-border)] bg-[var(--color-surface)] p-5 shadow-2xl" onMouseDown={(event) => event.stopPropagation()}>
            <div className="flex items-start justify-between gap-4">
              <div>
                <h2 className="text-base font-semibold text-[var(--color-text)]">Usage</h2>
                <p className="mt-1 text-sm text-[var(--color-text-muted)]">{usageChat.name}</p>
              </div>
              <button type="button" onClick={() => setUsageChat(null)} className="text-xl text-[var(--color-text-muted)]">×</button>
            </div>
            {usageLoading ? <p className="empty-state">Loading usage...</p> : usageData.length === 0 ? <p className="empty-state">No usage data recorded yet.</p> : (
              <>
                <UsageChart data={usageData} />
                <p className="text-center text-xs text-[var(--color-text-muted)]">
                  These are the total input and output tokens. Tool usage is not included.
                </p>
              </>
            )}
          </div>
        </div>
      )}
    </section>
  );
}
