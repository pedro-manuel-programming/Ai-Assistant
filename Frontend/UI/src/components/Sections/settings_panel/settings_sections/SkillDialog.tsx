import { useEffect, useState, type FormEvent } from "react";
import { Button } from "@/components/ui/button";
import { Dialog, DialogContent, DialogDescription, DialogHeader, DialogTitle } from "@/components/ui/dialog";
import { Input } from "@/components/ui/input";
import { useApp } from "@/logic/AppContext";

type Skill = { id?: number | string; name?: string; description?: string; content?: string };
const emptySkill = { name: "", description: "", content: "" };

export default function SkillDialog({ labId, skill, open, onOpenChange, onSaved }: {
  labId: number;
  skill: Skill | null;
  open: boolean;
  onOpenChange: (open: boolean) => void;
  onSaved: (skill: Skill) => void;
}) {
  const { labSettings } = useApp();
  const [form, setForm] = useState(emptySkill);
  const [error, setError] = useState("");
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    setForm(skill ? { name: skill.name || "", description: skill.description || "", content: skill.content || "" } : emptySkill);
    setError("");
  }, [skill, open]);

  const submit = async (event: FormEvent) => {
    event.preventDefault();
    setSaving(true);
    setError("");
    try {
      const saved = skill?.id === undefined
        ? await labSettings.skills.create(labId, form)
        : await labSettings.skills.update(labId, skill.id, form);
      onSaved(saved as Skill);
      onOpenChange(false);
    } catch {
      setError("Unable to save skill.");
    } finally {
      setSaving(false);
    }
  };

  return <Dialog open={open} onOpenChange={onOpenChange}>
    <DialogContent className="max-h-[90vh] w-[94vw] max-w-[42rem] overflow-y-auto border-[#e6dfd2] bg-[#fffdf8] shadow-2xl shadow-[#51483c]/15">
      <DialogHeader><DialogTitle>{skill ? "Edit skill" : "New skill"}</DialogTitle><DialogDescription>Reusable instructions for this lab.</DialogDescription></DialogHeader>
      <form onSubmit={(event) => void submit(event)} className="space-y-4">
        {error && <p role="alert" className="rounded-xl bg-red-50 p-3 text-sm text-red-700">{error}</p>}
        <label className="grid gap-2 text-sm font-medium text-[#665b50]">Skill name<Input required value={form.name} onChange={(event) => setForm({ ...form, name: event.target.value })} placeholder="Skill name" className="rounded-xl border-[#e6dfd2] bg-[#faf8f4]" /></label>
        <label className="grid gap-2 text-sm font-medium text-[#665b50]">Description<Input value={form.description} onChange={(event) => setForm({ ...form, description: event.target.value })} placeholder="Short description" className="rounded-xl border-[#e6dfd2] bg-[#faf8f4]" /></label>
        <label className="grid gap-2 text-sm font-medium text-[#665b50]">Instructions<textarea required value={form.content} onChange={(event) => setForm({ ...form, content: event.target.value })} placeholder="Instructions" rows={8} className="w-full resize-none rounded-xl border border-[#e6dfd2] bg-[#faf8f4] px-3 py-2 text-sm outline-none focus:border-[#b8a9ec]" /></label>
        <div className="flex justify-end border-t border-[#e6dfd2] pt-4"><Button type="submit" disabled={saving} className="rounded-xl bg-[#4b3f72] text-white hover:bg-[#3f345f]">{saving ? "Saving..." : skill ? "Save skill" : "Create skill"}</Button></div>
      </form>
    </DialogContent>
  </Dialog>;
}
