import { useEffect, useState } from "react";
import { FileText, Pencil, Plus, Trash2 } from "lucide-react";
import { Button } from "@/components/ui/button";
import { useApp } from "@/logic/AppContext";
import SystemPromptDialog, { type SystemPrompt } from "./SystemPromptDialog";

export default function LabSystemPromptsSetting({ labId }: { labId: number }) {
  const { labSettings } = useApp();
  const [prompts, setPrompts] = useState<SystemPrompt[]>([]);
  const [error, setError] = useState("");
  const [dialogOpen, setDialogOpen] = useState(false);
  const [editing, setEditing] = useState<SystemPrompt | null>(null);

  useEffect(() => {
    void labSettings.systemPrompts.findAll(labId)
      .then((items) => setPrompts(items as SystemPrompt[]))
      .catch(() => setError("Unable to load system prompts."));
  }, [labId]);

  const toggle = async (prompt: SystemPrompt) => {
    if (prompt.id === undefined) return;
    const available = prompt.available !== false;
    try {
      await labSettings.systemPrompts.setAvailable(labId, prompt.id, !available);
      setPrompts((current) => current.map((item) => item.id === prompt.id ? { ...item, available: !available } : item));
    } catch {
      setError("Unable to update prompt availability.");
    }
  };

  const remove = async (prompt: SystemPrompt) => {
    if (prompt.id === undefined || !window.confirm(`Delete "${prompt.name || "this prompt"}"?`)) return;
    try {
      await labSettings.systemPrompts.delete(labId, prompt.id);
      setPrompts((current) => current.filter((item) => item.id !== prompt.id));
    } catch {
      setError("Unable to delete system prompt.");
    }
  };

  return (
    <>
      <div className="mb-6">
        <p className="mb-2 text-xs font-semibold uppercase tracking-[0.18em] text-[#6f5fa8]">Lab settings</p>
        <h1 className="text-2xl font-semibold text-[#4b3f72]">System prompts</h1>
        <p className="mt-1 max-w-2xl text-sm leading-6 text-[#83786c]">Reusable instructions that shape model behavior when assigned to a chat. Keep them focused, clear and easy to identify.</p>
      </div>
      {error && <p role="alert" className="mb-4 text-sm text-red-600">{error}</p>}
        <section className="space-y-4 rounded-2xl border border-[#e6dfd2] bg-[#fffdf8] p-5 shadow-sm">
        <div className="flex items-center justify-between gap-3">
          <div><h2 className="flex items-center gap-2 font-semibold text-[#4b3f72]"><FileText className="size-4" />Lab prompts</h2><p className="mt-1 text-xs text-[#9a8f83]">{prompts.length} {prompts.length === 1 ? "prompt" : "prompts"} saved</p></div>
          <Button type="button" onClick={() => { setEditing(null); setDialogOpen(true); }} className="gap-2 rounded-xl bg-[#4b3f72] px-3 text-white hover:bg-[#3f345f]"><Plus className="size-4" /><span className="hidden sm:inline">New prompt</span><span className="sm:hidden">Add</span></Button>
        </div>
        {prompts.length === 0 && <div className="rounded-2xl border border-dashed border-[#d8cde9] bg-[#faf8f4] px-5 py-10 text-center"><div className="mx-auto mb-3 grid size-11 place-items-center rounded-2xl bg-[#ebe7f5] text-[#6f5fa8]"><FileText className="size-5" /></div><p className="font-medium text-[#4b3f72]">No system prompts yet</p><p className="mx-auto mt-1 max-w-sm text-sm leading-6 text-[#83786c]">Create a prompt for review standards, writing style or other repeatable chat instructions.</p><Button type="button" onClick={() => { setEditing(null); setDialogOpen(true); }} variant="outline" className="mt-4 rounded-xl border-[#d8cde9] text-[#4b3f72]">Create your first prompt</Button></div>}
        {prompts.map((prompt) => (
          <div key={prompt.id} className="group flex flex-col gap-4 rounded-2xl border border-[#e6dfd2] bg-[#fffdf8] p-4 sm:flex-row sm:items-start sm:justify-between">
             <div className="min-w-0 flex-1">
              <p className="font-semibold text-[#29252d]">{prompt.name || "Untitled prompt"}</p>
              <p className="mt-1 text-sm text-[#83786c]">{prompt.description || "No description"}</p>
            </div>
             <div className="flex shrink-0 items-center justify-between gap-2 border-t border-[#eee9e2] pt-3 sm:flex-col sm:items-end sm:border-0 sm:pt-0">
               <button type="button" role="switch" aria-checked={prompt.available !== false} onClick={() => void toggle(prompt)} className={`rounded-full px-3 py-1.5 text-xs font-medium transition-colors ${prompt.available !== false ? "bg-[#d8cdfb] text-[#3f345f] hover:bg-[#cfc1fa]" : "bg-[#eeeae5] text-[#83786c] hover:bg-[#e4ded7]"}`}>{prompt.available !== false ? "Disable" : "Enable"}</button>
               <div className="flex items-center gap-1"><button type="button" aria-label={`Edit ${prompt.name || "system prompt"}`} onClick={() => { setEditing(prompt); setDialogOpen(true); }} className="rounded-lg p-2 text-[#83786c] transition-colors hover:bg-[#f2efff] hover:text-[#665b50]"><Pencil className="size-4" /></button><button type="button" aria-label={`Delete ${prompt.name || "system prompt"}`} onClick={() => void remove(prompt)} className="rounded-lg p-2 text-[#a35455] transition-colors hover:bg-red-50 hover:text-red-700"><Trash2 className="size-4" /></button></div>
             </div>
          </div>
        ))}
      </section>
       <SystemPromptDialog labId={labId} prompt={editing} open={dialogOpen} onOpenChange={(open) => { setDialogOpen(open); if (!open) setEditing(null); }} onSaved={(saved) => setPrompts((current) => editing?.id === undefined ? [...current, saved as SystemPrompt] : current.map((item) => item.id === editing.id ? saved as SystemPrompt : item))} />
    </>
  );
}
