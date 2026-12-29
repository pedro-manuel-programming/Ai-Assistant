import { useEffect, useState } from "react";
import { Button } from "@/components/ui/button";
import { Dialog, DialogContent, DialogDescription, DialogHeader, DialogTitle } from "@/components/ui/dialog";
import { Input } from "@/components/ui/input";
import { useApp, type WorkspaceItem } from "@/logic/AppContext";

interface Props { chat: WorkspaceItem | undefined; open: boolean; onOpenChange: (open: boolean) => void }

export default function RenameChatDialog({ chat, open, onOpenChange }: Props) {
  const { updateChat } = useApp();
  const [name, setName] = useState("");
  const [saving, setSaving] = useState(false);

  useEffect(() => { setName(chat?.name || ""); }, [chat, open]);

  const save = async () => {
    if (!chat || !name.trim()) return;
    setSaving(true);
    try {
      await updateChat(chat.id, { name: name.trim() });
      onOpenChange(false);
    } finally {
      setSaving(false);
    }
  };

  return <Dialog open={open} onOpenChange={onOpenChange}><DialogContent className="w-[min(94vw,28rem)] border-[#e6dfd2] bg-[#fffdf8] shadow-2xl shadow-[#51483c]/15"><DialogHeader><DialogTitle>Rename chat</DialogTitle><DialogDescription>Choose a new name for this conversation.</DialogDescription></DialogHeader><Input autoFocus value={name} onChange={(event) => setName(event.target.value)} onKeyDown={(event) => { if (event.key === "Enter") void save(); }} placeholder="Chat name" className="rounded-xl border-[#e6dfd2] bg-[#faf8f4]" /><div className="flex justify-end border-t border-[#e6dfd2] pt-4"><Button type="button" onClick={() => void save()} disabled={saving || !name.trim()} className="rounded-xl bg-[#4b3f72] text-white hover:bg-[#3f345f]">{saving ? "Saving..." : "Rename"}</Button></div></DialogContent></Dialog>;
}
