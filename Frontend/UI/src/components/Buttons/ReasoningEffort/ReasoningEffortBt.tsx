import { BrainCircuit, Check, ChevronDown } from "lucide-react";
import { useEffect, useRef, useState } from "react";
import { useApp } from "@/logic/AppContext";

type Effort = string;

const effortLabel = (value: string) => value === "xhigh" ? "XHigh" : value.charAt(0).toUpperCase() + value.slice(1);

const effortDescription = (value: string) => ({
  minimal: "Minimal reasoning",
  low: "Faster, lighter reasoning",
  medium: "Balanced reasoning",
  high: "More deliberate reasoning",
  xhigh: "Extended reasoning",
  max: "Maximum supported reasoning",
}[value] || "Supported reasoning effort");

export default function ReasoningEffortBt() {
  const { reasoningEffort, setReasoningEffort, currentModel, currentModelPath, loadModels } = useApp();
  const [open, setOpen] = useState(false);
  const containerRef = useRef<HTMLDivElement>(null);
  const [supported, setSupported] = useState<string[]>([]);
  useEffect(() => {
    void loadModels().then((models) => {
      const model = models.find((item) =>
        (item.id || item.name) === currentModel && item.provider === currentModelPath,
      ) || models.find((item) => (item.id || item.name) === currentModel);
      const values = (model?.reasoningEfforts || model?.reasoning_efforts || []) as unknown[];
      const next = [...new Set(values.map(String).filter(Boolean))];
      setSupported(next);
      if (reasoningEffort && !next.includes(reasoningEffort)) setReasoningEffort(null);
    }).catch(() => setSupported([]));
  }, [currentModel, currentModelPath]);

  useEffect(() => {
    if (!open) return;
    const closeOnOutsidePointer = (event: PointerEvent) => {
      if (!containerRef.current?.contains(event.target as Node)) setOpen(false);
    };
    document.addEventListener("pointerdown", closeOnOutsidePointer);
    return () => document.removeEventListener("pointerdown", closeOnOutsidePointer);
  }, [open]);
  const choices = [
    { value: null, label: "Auto", description: "Let the model decide" },
    ...supported.map((value) => ({ value, label: effortLabel(value), description: effortDescription(value) })),
  ];
  const current = choices.find((choice) => choice.value === reasoningEffort) || choices[0];

  return <div ref={containerRef} className="relative">
    <button type="button" onClick={() => setOpen((value) => !value)} aria-expanded={open} aria-label="Reasoning effort" className="flex items-center gap-1.5 rounded-xl border border-[#e6dfd2] bg-[#fffdf8] px-2.5 py-2 text-[10px] font-semibold uppercase tracking-wide text-[#665b50] transition-colors hover:bg-[#f2efff]">
      <BrainCircuit className="size-3.5 text-[#6f5fa8]" />{current.label}<ChevronDown className={`size-3 transition-transform ${open ? "rotate-180" : ""}`} />
    </button>
    {open && <div className="absolute bottom-full left-0 z-30 mb-2 w-52 rounded-2xl border border-[#e6dfd2] bg-[#fffdf8] p-1.5 shadow-xl shadow-[#51483c]/15">
      <p className="px-2.5 pb-1.5 pt-2 text-[10px] font-semibold uppercase tracking-[0.14em] text-[#9a8f83]">Reasoning effort</p>
      {choices.map((choice) => { const disabled = choice.value !== null && !supported.includes(choice.value); return <button key={choice.label} type="button" disabled={disabled} onClick={() => { setReasoningEffort(choice.value); setOpen(false); }} className={`flex w-full items-center gap-2 rounded-xl px-2.5 py-2 text-left ${disabled ? "cursor-not-allowed opacity-40" : "hover:bg-[#f2efff]"}`} title={disabled ? "Not supported by the selected model" : undefined}><span className="grid size-4 place-items-center text-[#6f5fa8]">{choice.value === reasoningEffort && <Check className="size-3.5" />}</span><span><span className="block text-xs font-semibold text-[#29252d]">{choice.label}</span><span className="block text-[11px] text-[#83786c]">{choice.description}</span></span></button>; })}
    </div>}
  </div>;
}
