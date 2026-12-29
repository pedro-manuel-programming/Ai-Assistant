import { useState } from "react";
import { Button } from "@/components/ui/button";
import DecisionModelPickerBt from "@/components/Buttons/DecisionModelPicker/DecisionModelPickerBt";
import { useApp } from "@/logic/AppContext";

export default function LabOptimizationsSetting({ labId }: { labId: number }) {
  const { workspace, labSettings } = useApp();
  const lab = workspace.labs.get(labId);
  const [context, setContext] = useState(lab?.defaultContextDecisionPruning === true);
  const [tools, setTools] = useState(lab?.defaultToolDecisionPruning === true);
  const [skills, setSkills] = useState(lab?.defaultSkillDecisionPruning === true);
  const [threshold, setThreshold] = useState(Number(lab?.defaultDecisionThreshold ?? 0.5));
  const [decisionModel, setDecisionModel] = useState(String(lab?.defaultContextDecisionModel || lab?.defaultToolDecisionModel || ""));
  const [saving, setSaving] = useState(false);
  const [status, setStatus] = useState("");
  const save = async () => {
    setSaving(true); setStatus("");
    try {
      await labSettings.update(labId, { default_context_decision_pruning: context, default_tool_decision_pruning: tools, default_skill_decision_pruning: skills, default_decision_threshold: threshold, default_context_decision_model: decisionModel, default_tool_decision_model: decisionModel });
      setStatus("Changes saved.");
    } catch { setStatus("Unable to save changes."); } finally { setSaving(false); }
  };
  return <><div className="mb-6"><p className="mb-2 text-xs font-semibold uppercase tracking-[0.18em] text-[#6f5fa8]">Lab settings</p><h1 className="text-2xl font-semibold text-[#4b3f72]">Optimizations</h1><p className="mt-1 text-sm text-[#83786c]">Choose optimization defaults inherited by new chats.</p></div><section className="space-y-4 rounded-2xl border border-[#e6dfd2] bg-[#fffdf8] p-5 shadow-sm">
    <OptimizationToggle label="Prune chat context by default" description="Use the Decisions model to select relevant history before sending a request." checked={context} onChange={setContext} />
    <OptimizationToggle label="Prune tools by default" description="Use the Decisions model to select relevant tools for each question." checked={tools} onChange={setTools} />
    <OptimizationToggle label="Prune skills by default" description="Provide only relevant skills to the model." checked={skills} onChange={setSkills} />
    <label className="grid gap-2 border-t border-[#e6dfd2] pt-4 text-sm font-medium text-[#665b50]">Decision model<DecisionModelPickerBt value={decisionModel} onChange={setDecisionModel} /><span className="text-xs font-normal text-[#83786c]">Used for combined tool and chat-context pruning.</span></label>
    <label className="grid gap-2 border-t border-[#e6dfd2] pt-4 text-sm font-medium text-[#665b50]">Decision threshold: {Math.round(threshold * 100)}%<input type="range" min="0.5" max="0.95" step="0.01" value={threshold} onChange={(event) => setThreshold(Number(event.target.value))} className="accent-[#4b3f72]" /><span className="text-xs font-normal text-[#83786c]">Higher values require more confidence before pruning.</span></label>
    <div className="flex items-center justify-end gap-3 border-t border-[#e6dfd2] pt-4"><span className="text-xs text-[#83786c]">{status}</span><Button type="button" onClick={() => void save()} disabled={saving} className="rounded-xl bg-[#4b3f72] text-white hover:bg-[#3f345f]">{saving ? "Saving..." : "Save changes"}</Button></div>
  </section></>;
}

function OptimizationToggle({ label, description, checked, onChange }: { label: string; description: string; checked: boolean; onChange: (value: boolean) => void }) {
  return <label className="flex items-start gap-3 rounded-xl border border-[#e6dfd2] bg-[#faf8f4] p-3 text-sm text-[#29252d]"><input type="checkbox" checked={checked} onChange={(event) => onChange(event.target.checked)} className="mt-1 accent-[#4b3f72]" /><span><span className="block font-medium">{label}</span><span className="mt-1 block text-xs text-[#83786c]">{description}</span></span></label>;
}
