import { useState } from "react";
import { Button } from "@/components/ui/button";
import { Dialog, DialogContent, DialogDescription, DialogHeader, DialogTitle } from "@/components/ui/dialog";
import { Input } from "@/components/ui/input";
import { useApp, type WorkspaceItem } from "@/logic/AppContext";

interface Props { open: boolean; onOpenChange: (open: boolean) => void; onCreated: (lab: WorkspaceItem) => void }

export default function CreateLabDialog({ open, onOpenChange, onCreated }: Props) {
  const { workspace } = useApp();
  const [name, setName] = useState("");
  const [description, setDescription] = useState("");
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState("");
  const save = async () => {
    if (!name.trim()) return;
    setSaving(true); setError("");
    try { const lab = await workspace.createLab(name, description); onCreated(lab); setName(""); setDescription(""); onOpenChange(false); }
    catch (cause) { setError(cause instanceof Error ? cause.message : "Unable to create lab."); }
    finally { setSaving(false); }
  };
  return <Dialog open={open} onOpenChange={onOpenChange}><DialogContent className="w-[min(94vw,32rem)] border-[#e6dfd2] bg-[#fffdf8] shadow-2xl shadow-[#51483c]/15"><DialogHeader><DialogTitle>Create a new lab</DialogTitle><DialogDescription>Set up a separate workspace for your conversations and tools.</DialogDescription></DialogHeader>{error && <p className="rounded-xl bg-red-50 p-3 text-sm text-red-700">{error}</p>}<div className="space-y-4"><label className="grid gap-2 text-sm font-medium text-[#665b50]">Lab name<Input autoFocus value={name} onChange={(event) => setName(event.target.value)} placeholder="Research lab" className="rounded-xl border-[#e6dfd2] bg-[#faf8f4]" /></label><label className="grid gap-2 text-sm font-medium text-[#665b50]">Description<textarea value={description} onChange={(event) => setDescription(event.target.value)} rows={3} placeholder="What is this lab for?" className="w-full resize-none rounded-xl border border-[#e6dfd2] bg-[#faf8f4] px-3 py-2 text-sm outline-none focus:border-[#b8a9ec]" /></label></div><div className="flex justify-end border-t border-[#e6dfd2] pt-4"><Button type="button" onClick={() => void save()} disabled={saving || !name.trim()} className="rounded-xl bg-[#4b3f72] text-white hover:bg-[#3f345f]">{saving ? "Creating..." : "Create lab"}</Button></div></DialogContent></Dialog>;
}
