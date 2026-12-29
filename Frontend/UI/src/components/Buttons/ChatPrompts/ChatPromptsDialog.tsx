import { useEffect, useState } from "react";
import { Button } from "@/components/ui/button";
import { Dialog, DialogContent, DialogDescription, DialogHeader, DialogTitle } from "@/components/ui/dialog";
import { useApp } from "@/logic/AppContext";

type SystemPrompt = { id?: number | string; name?: string; description?: string; available?: boolean };

export default function ChatPromptsDialog({ chatId, labId, open, onOpenChange }: {
  chatId: number;
  labId: number | null;
  open: boolean;
  onOpenChange: (open: boolean) => void;
}) {
  const { labSettings } = useApp();
  const [prompts, setPrompts] = useState<SystemPrompt[]>([]);
  const [assigned, setAssigned] = useState<Set<string>>(new Set());
  const [error, setError] = useState("");

  useEffect(() => {
    if (!open || labId === null) return;
    setError("");
    void Promise.all([
      labSettings.systemPrompts.findAll(labId),
      labSettings.systemPrompts.findForChat(labId, chatId),
    ]).then(([available, current]) => {
      setPrompts(available as SystemPrompt[]);
      setAssigned(new Set((current as SystemPrompt[]).map((prompt) => String(prompt.id))));
    }).catch(() => setError("Unable to load chat prompts."));
  }, [chatId, labId, open]);

  const assign = async (prompt: SystemPrompt) => {
    if (labId === null || prompt.id === undefined || prompt.available === false) return;
    try {
      await labSettings.systemPrompts.assignToChat(labId, chatId, prompt.id);
      setAssigned((current) => new Set(current).add(String(prompt.id)));
    } catch {
      setError("Unable to assign prompt to this chat.");
    }
  };

  return (
    <Dialog open={open} onOpenChange={onOpenChange}>
      <DialogContent className="w-[min(94vw,38rem)] border-[#e6dfd2] bg-[#fffdf8] shadow-2xl">
        <DialogHeader>
          <DialogTitle>Chat system prompts</DialogTitle>
          <DialogDescription>Available prompts assigned to this chat are included in model instructions.</DialogDescription>
        </DialogHeader>
        {error && <p role="alert" className="text-sm text-red-600">{error}</p>}
        <div className="max-h-[min(28rem,55dvh)] space-y-2 overflow-y-auto">
          {prompts.length === 0 && <p className="rounded-xl bg-muted p-4 text-sm text-muted-foreground">No system prompts are available in this lab.</p>}
          {prompts.map((prompt) => {
            const isAssigned = prompt.id !== undefined && assigned.has(String(prompt.id));
            const disabled = prompt.available === false || isAssigned;
            return <div key={prompt.id} className="flex items-center justify-between gap-3 rounded-xl border border-[#e6dfd2] p-3">
              <div className="min-w-0"><p className="truncate text-sm font-medium text-[#29252d]">{prompt.name}</p><p className="truncate text-xs text-[#83786c]">{prompt.description || "No description"}</p></div>
              <Button type="button" size="sm" variant={isAssigned ? "outline" : "default"} disabled={disabled} onClick={() => void assign(prompt)}>{isAssigned ? "Assigned" : prompt.available === false ? "Disabled" : "Assign"}</Button>
            </div>;
          })}
        </div>
      </DialogContent>
    </Dialog>
  );
}
