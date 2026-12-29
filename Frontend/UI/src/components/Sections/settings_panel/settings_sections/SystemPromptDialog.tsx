import { useEffect, useState, type FormEvent } from "react";
import { Check, FileText } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Dialog, DialogContent, DialogDescription, DialogHeader, DialogTitle } from "@/components/ui/dialog";
import { Input } from "@/components/ui/input";
import { useApp } from "@/logic/AppContext";

const initialForm = { name: "", description: "", content: "", available: true };
export type SystemPrompt = { id?: number | string; name?: string; description?: string; content?: string; available?: boolean };

export default function SystemPromptDialog({ labId, prompt, open, onOpenChange, onSaved }: {
  labId: number;
  prompt?: SystemPrompt | null;
  open: boolean;
  onOpenChange: (open: boolean) => void;
  onSaved: (prompt: Record<string, unknown>) => void;
}) {
  const { labSettings } = useApp();
  const [form, setForm] = useState(initialForm);
  const [error, setError] = useState("");
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    setForm(prompt ? { name: prompt.name || "", description: prompt.description || "", content: prompt.content || "", available: prompt.available !== false } : initialForm);
    setError("");
  }, [prompt, open]);

  const submit = async (event: FormEvent) => {
    event.preventDefault();
    setSaving(true);
    setError("");
    try {
      const saved = prompt?.id === undefined
        ? await labSettings.systemPrompts.create(labId, form)
        : await labSettings.systemPrompts.update(labId, prompt.id, form);
      if (prompt?.id !== undefined && form.available !== (prompt.available !== false)) {
        await labSettings.systemPrompts.setAvailable(labId, prompt.id, form.available);
      }
      onSaved({ ...saved, available: form.available });
      setForm(initialForm);
      onOpenChange(false);
    } catch {
      setError("Unable to save system prompt.");
    } finally {
      setSaving(false);
    }
  };

  const contentLength = form.content.length;

  return <Dialog open={open} onOpenChange={onOpenChange}>
    <DialogContent className="max-h-[92vh] w-[94vw] max-w-none overflow-y-auto border-[#e6dfd2] bg-[#fffdf8] shadow-2xl shadow-[#51483c]/15 md:w-[50vw] md:!max-w-[50vw]">
      <DialogHeader className="sr-only"><DialogTitle>{prompt ? "Edit system prompt" : "Create a system prompt"}</DialogTitle><DialogDescription>Configure reusable instructions for this lab.</DialogDescription></DialogHeader>
      <form onSubmit={(event) => void submit(event)} className="space-y-5">
        {error && <p role="alert" className="rounded-xl border border-red-200 bg-red-50 p-3 text-sm text-red-700">{error}</p>}
        <label className="grid gap-2 text-sm font-medium text-[#665b50]">Name
          <Input required autoFocus value={form.name} onChange={(event) => setForm({ ...form, name: event.target.value })} placeholder="e.g. Concise technical reviewer" className="h-11 rounded-xl border-[#e6dfd2] bg-[#faf8f4]" />
          <span className="text-xs font-normal text-[#9a8f83]">Give this prompt a name you will recognize while choosing it for a chat.</span>
        </label>
        <label className="grid gap-2 text-sm font-medium text-[#665b50]">Short description <span className="font-normal text-[#9a8f83]">Optional</span>
          <Input value={form.description} onChange={(event) => setForm({ ...form, description: event.target.value })} placeholder="What should this prompt help with?" className="h-11 rounded-xl border-[#e6dfd2] bg-[#faf8f4]" />
        </label>
        <label className="grid gap-2 text-sm font-medium text-[#665b50]"><span className="flex items-center gap-2"><FileText className="size-4 text-[#6f5fa8]" />Instructions</span>
          <textarea required value={form.content} onChange={(event) => setForm({ ...form, content: event.target.value })} placeholder="Write clear instructions for the model..." rows={10} className="w-full resize-y rounded-xl border border-[#e6dfd2] bg-[#faf8f4] px-3 py-3 text-sm leading-6 outline-none transition-colors placeholder:text-[#b0a59a] focus:border-[#a998dc] focus:ring-2 focus:ring-[#d8cdfb]" />
          <span className="flex justify-between text-xs font-normal text-[#9a8f83]"><span>Use direct, specific instructions. Avoid including secrets.</span><span>{contentLength.toLocaleString()} characters</span></span>
        </label>
        <label className="flex cursor-pointer items-start gap-3 rounded-2xl border border-[#e6dfd2] bg-[#faf8f4] p-4 text-sm text-[#665b50] transition-colors hover:border-[#c9bde9]">
          <input type="checkbox" checked={form.available} onChange={(event) => setForm({ ...form, available: event.target.checked })} className="mt-0.5 size-4 accent-[#4b3f72]" />
          <span><span className="flex items-center gap-2 font-semibold text-[#29252d]"><Check className="size-4 text-[#6f5fa8]" />Make available to chats</span><span className="mt-1 block text-xs leading-5 text-[#83786c]">When disabled, this prompt stays saved but will not be offered for chat assignment.</span></span>
        </label>
        <div className="flex flex-col-reverse gap-2 border-t border-[#e6dfd2] pt-4 sm:flex-row sm:justify-end"><Button type="button" variant="outline" onClick={() => onOpenChange(false)} disabled={saving} className="rounded-xl border-[#d8cde9] text-[#665b50]">Cancel</Button><Button type="submit" disabled={saving || !form.name.trim() || !form.content.trim()} className="rounded-xl bg-[#4b3f72] px-5 text-white hover:bg-[#3f345f]">{saving ? "Saving..." : prompt ? "Save changes" : "Create prompt"}</Button></div>
      </form>
    </DialogContent>
  </Dialog>;
}
