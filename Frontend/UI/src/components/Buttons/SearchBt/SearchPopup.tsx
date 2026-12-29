import { Search } from "lucide-react";
import { useMemo, useState } from "react";
import { Input } from "@/components/ui/input";
import { useApp } from "@/logic/AppContext";

interface SearchPopupProps {
  onSelect: () => void;
}

export default function SearchPopup({ onSelect }: SearchPopupProps) {
  const { workspace } = useApp();
  const [query, setQuery] = useState("");
  const chats = useMemo(() => {
    const normalizedQuery = query.trim().toLowerCase();
    return Array.from(workspace.chats.values())
      .filter((chat) => !normalizedQuery || String(chat.name || `Chat ${chat.id}`).toLowerCase().includes(normalizedQuery))
      .sort((first, second) => {
        const firstDate = new Date(String(first.createdDate || 0)).getTime();
        const secondDate = new Date(String(second.createdDate || 0)).getTime();
        return secondDate - firstDate || second.id - first.id;
      });
  }, [query, workspace.chats]);

  return (
    <div className="grid min-h-0 min-w-0 grid-rows-[auto_minmax(0,1fr)] gap-3">
      <div className="relative">
        <Search className="pointer-events-none absolute left-3 top-1/2 size-4 -translate-y-1/2 text-muted-foreground" />
        <Input autoFocus value={query} onChange={(event) => setQuery(event.target.value)} placeholder="Search chats..." className="h-10 rounded-xl border-[#e6dfd2] bg-[#faf8f4] pl-9" />
      </div>
      <div className="min-h-0 overflow-y-auto rounded-xl border border-border p-1">
        {chats.length === 0 ? <p className="p-5 text-center text-sm text-muted-foreground">No chats found.</p> : chats.map((chat) => (
          <button key={chat.id} type="button" onClick={() => { void workspace.setCurrentChat(chat.id); onSelect(); }} className={`w-full rounded-lg px-3 py-2.5 text-left text-sm transition-colors ${workspace.current_chat === chat.id ? "bg-accent font-medium text-accent-foreground" : "text-foreground hover:bg-muted"}`}>
            <span className="block truncate">{chat.name || `Chat ${chat.id}`}</span>
          </button>
        ))}
      </div>
    </div>
  );
}
