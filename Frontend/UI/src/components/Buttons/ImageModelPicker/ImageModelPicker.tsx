import { Cpu } from "lucide-react";
import { useEffect, useState } from "react";
import { Button } from "@/components/ui/button";
import { Dialog, DialogContent, DialogDescription, DialogHeader, DialogTitle, DialogTrigger } from "@/components/ui/dialog";
import { Input } from "@/components/ui/input";
import { useApp } from "@/logic/AppContext";
import ProviderIcon from "@/components/ProviderIcon/ProviderIcon";

interface Props { value: string; onChange: (value: string) => void }
type Model = { id?: string; name?: string; provider?: string; architecture?: { output_modalities?: string[] } };

const displayModelName = (model: Model) => {
  if (model.name) return model.name;
  const id = model.id || "";
  return id.includes("/") ? id.slice(id.indexOf("/") + 1) : id;
};

export default function ImageModelPicker({ value, onChange }: Props) {
  const { loadModels } = useApp();
  const [open, setOpen] = useState(false);
  const [models, setModels] = useState<Model[]>([]);
  const [query, setQuery] = useState("");
  const [loading, setLoading] = useState(false);

  useEffect(() => {
    if (!open) return;
    setLoading(true);
    void loadModels().then(setModels).finally(() => setLoading(false));
  }, [open]);

  const visibleModels = models.filter((model) => {
    const supportsImageOutput = model.architecture?.output_modalities?.some((modality) => modality.toLowerCase() === "image");
    return supportsImageOutput && `${model.id || ""} ${model.name || ""}`.toLowerCase().includes(query.toLowerCase());
  });

  return <Dialog open={open} onOpenChange={setOpen}>
     <DialogTrigger render={<Button type="button" variant="ghost" className="h-10 w-full justify-between rounded-xl border border-[#e6dfd2] bg-[#faf8f4] px-3 text-left text-[#665b50] hover:bg-[#f2efff] hover:text-[#4b3f72]"><span className="flex min-w-0 items-center gap-2"><ProviderIcon provider={models.find((model) => (model.id || model.name) === value)?.id} broker={models.find((model) => (model.id || model.name) === value)?.provider} size="sm" /><span className="truncate">{value || "Choose image model"}</span></span><span className="text-xs text-[#83786c]">Select</span></Button>} />
    <DialogContent className="max-h-[85vh] w-[94vw] max-w-[42rem] overflow-y-auto border-[#e6dfd2] bg-[#fffdf8] sm:max-w-[42rem]">
      <DialogHeader><DialogTitle>Choose image model</DialogTitle><DialogDescription>Select the model used by this native tool.</DialogDescription></DialogHeader>
      <Input value={query} onChange={(event) => setQuery(event.target.value)} placeholder="Search models..." className="rounded-xl border-[#e6dfd2] bg-[#faf8f4]" />
       <div className="max-h-72 space-y-2 overflow-y-auto">{loading && <p className="py-4 text-center text-sm text-[#83786c]">Loading models...</p>}{visibleModels.map((model) => { const id = model.id || model.name || ""; return <button key={id} type="button" onClick={() => { onChange(id); setOpen(false); }} className={`w-full rounded-xl border px-3 py-3 text-left ${value === id ? "border-[#8b7ac7] bg-[#d8cdfb] text-[#3f345f]" : "border-[#e6dfd2] bg-[#fffdf8] text-[#665b50] hover:bg-[#f2efff]"}`}><span className="flex min-w-0 items-center gap-2"><ProviderIcon provider={model.id} broker={model.provider} size="sm" /><span className="min-w-0"><span className="block truncate text-sm font-medium">{displayModelName(model)}</span>{model.name && <span className="block truncate text-xs text-[#83786c]">{id}</span>}</span></span></button>; })}</div>
    </DialogContent>
  </Dialog>;
}
