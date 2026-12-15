import { useEffect, useState } from "react";
import ChatSearchView from "./chat_search_view/ChatSearchView.jsx";

export default function ChatSearchPopup({ localData, onClose }) {
  const [currentLab, setCurrentLab] = useState(localData.currentUserLab);
  const [query, setQuery] = useState("");

  useEffect(
    () =>
      localData.subscribe((data) => {
        setCurrentLab(data.currentUserLab);
      }),
    [localData],
  );

  useEffect(() => {
    const closeOnEscape = (event) => event.key === "Escape" && onClose();
    document.addEventListener("keydown", closeOnEscape);
    return () => document.removeEventListener("keydown", closeOnEscape);
  }, [onClose]);

  const chats = (currentLab?.chats || []).filter((chat) =>
    chat.name.toLowerCase().includes(query.toLowerCase().trim()),
  );

  return (
    <ChatSearchView
      query={query}
      chats={chats}
      onQueryChange={setQuery}
      onSelectChat={(chat) => {
        localData.changeCurrentChat(chat);
        onClose();
      }}
      onClose={onClose}
    />
  );
}
