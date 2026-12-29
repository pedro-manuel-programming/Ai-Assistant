import { SlidersHorizontal } from "lucide-react";
import { useEffect, useState } from "react";
import { Button } from "@/components/ui/button";
import { Dialog, DialogContent, DialogDescription, DialogHeader, DialogTitle } from "@/components/ui/dialog";
import { useApp, type WorkspaceItem } from "@/logic/AppContext";

interface Props { chat: WorkspaceItem | undefined; open: boolean; onOpenChange: (open: boolean) => void }

export default function ChatSettingsDialog({ chat, open, onOpenChange }: Props) {
  const { updateChat } = useApp();
  const [context, setContext] = useState(false);
  const [tools, setTools] = useState(false);
  const [skills, setSkills] = useState(false);
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    if (!chat) return;
    setContext(chat.contextDecisionPruning === true);
    setTools(chat.toolDecisionPruning === true);
    setSkills(chat.skillDecisionPruning === true);
  }, [chat, open]);

  const save = async () => {
    if (!chat) return;
    setSaving(true);
    try {
      await updateChat(chat.id, { contextDecisionPruning: context, toolDecisionPruning: tools, skillDecisionPruning: skills });
      onOpenChange(false);
    } finally {
      setSaving(false);
    }
  };

  return <Dialog open={open} onOpenChange={onOpenChange}><DialogContent className="w-[min(94vw,40rem)] border-[#e6dfd2] bg-[#fffdf8] shadow-2xl shadow-[#51483c]/15"><DialogHeader><DialogTitle>Chat settings</DialogTitle><DialogDescription>{chat?.name || "Configure this chat"}</DialogDescription></DialogHeader><div className="space-y-3"><SettingToggle label="Prune conversation context" description="Keep only relevant history blocks." checked={context} onChange={setContext} /><SettingToggle label="Prune available tools" description="Provide only tools relevant to the question." checked={tools} onChange={setTools} /><SettingToggle label="Prune skills" description="Provide only skills relevant to the question." checked={skills} onChange={setSkills} /></div><div className="flex justify-end border-t border-[#e6dfd2] pt-4"><Button type="button" onClick={() => void save()} disabled={saving} className="rounded-xl bg-[#4b3f72] text-white hover:bg-[#3f345f]">{saving ? "Saving..." : "Save changes"}</Button></div></DialogContent></Dialog>;
}

function SettingToggle({ label, description, checked, onChange }: { label: string; description: string; checked: boolean; onChange: (checked: boolean) => void }) {
  return <label className="flex items-start gap-3 rounded-xl border border-[#e6dfd2] bg-[#faf8f4] p-3 text-sm text-[#29252d]"><input type="checkbox" checked={checked} onChange={(event) => onChange(event.target.checked)} className="mt-1 accent-[#4b3f72]" /><span><span className="block font-medium">{label}</span><span className="mt-1 block text-xs text-[#83786c]">{description}</span></span></label>;
}
