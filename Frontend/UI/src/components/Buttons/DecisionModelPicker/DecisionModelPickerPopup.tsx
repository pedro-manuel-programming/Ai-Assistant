import { useEffect, useState } from "react";
import { Input } from "@/components/ui/input";
import { useApp } from "@/logic/AppContext";

interface DecisionModelPickerPopupProps {
  value: string;
  onSelect: (model: string) => void;
}

export default function DecisionModelPickerPopup({ value, onSelect }: DecisionModelPickerPopupProps) {
  const { loadDecisionModels } = useApp();
  const [models, setModels] = useState<Array<{ id?: string; name?: string }>>([]);
  const [query, setQuery] = useState("");
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    setLoading(true);
    void loadDecisionModels().then(setModels).finally(() => setLoading(false));
  }, []);

  const visibleModels = models.filter((model) => `${model.id || ""} ${model.name || ""}`.toLowerCase().includes(query.toLowerCase()));

  return <div className="space-y-3">
    <Input value={query} onChange={(event) => setQuery(event.target.value)} placeholder="Search decision models..." className="rounded-xl border-[#e6dfd2] bg-[#faf8f4]" />
    <div className="max-h-64 space-y-2 overflow-y-auto">
      {loading && <p className="py-4 text-center text-sm text-[#83786c]">Loading decision models...</p>}
      {!loading && visibleModels.length === 0 && <p className="py-4 text-center text-sm text-[#83786c]">No decision models found.</p>}
      {visibleModels.map((model) => {
        const id = model.id || model.name || "";
        return <button key={id} type="button" onClick={() => onSelect(id)} className={`w-full rounded-xl border px-3 py-3 text-left ${value === id ? "border-[#8b7ac7] bg-[#d8cdfb] text-[#3f345f]" : "border-[#e6dfd2] bg-[#fffdf8] text-[#665b50] hover:border-[#c7b7ff] hover:bg-[#f2efff]"}`}><span className="block truncate text-sm font-medium">{model.name || id}</span>{model.name && <span className="block truncate text-xs text-[#83786c]">{id}</span>}</button>;
      })}
    </div>
  </div>;
}
