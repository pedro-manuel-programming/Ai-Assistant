import { useEffect, useState } from "react";
import { LuNotebookPen } from "react-icons/lu";

export default function ChatCreateButton({
  api,
  userData,
  localData,
  compact = false,
}) {
  const [currentLab, setCurrentLab] = useState(localData.currentUserLab);

  useEffect(
    () =>
      localData.subscribe((data) => {
        setCurrentLab(data.currentUserLab);
      }),
    [localData],
  );

  const createChat = () => {
    if (!currentLab) return;
    localData.changeCurrentChat(null);
  };

  return (
    <div className={compact ? "grid gap-1" : "grid gap-1"}>
      <button
        type="button"
        onClick={createChat}
        disabled={!currentLab}
        className={
          compact
            ? "icon-button"
            : "flex h-9 w-full items-center justify-start gap-2 rounded-lg px-2 text-left text-sm font-medium text-[var(--color-text-muted)] transition-all duration-200 hover:bg-[var(--color-surface-hover)] hover:text-[var(--color-accent)] active:scale-[.98] disabled:cursor-not-allowed disabled:opacity-50"
        }
         title={compact ? "New chat" : undefined}
      >
        <LuNotebookPen className="h-4 w-4 shrink-0" aria-hidden="true" />
        {!compact && "New chat"}
      </button>
    </div>
  );
}
