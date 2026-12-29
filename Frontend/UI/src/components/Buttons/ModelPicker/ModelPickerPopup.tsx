import { useEffect, useMemo, useState } from "react";
import { ArrowDownToLine, ArrowUpFromLine, ChevronDown } from "lucide-react";
import { Input } from "@/components/ui/input";
import { useApp } from "@/logic/AppContext";
import ProviderIcon from "@/components/ProviderIcon/ProviderIcon";

interface ModelPickerPopupProps {
  open: boolean;
  onSelect: () => void;
}

const displayModelName = (model: { id?: string; name?: string }) => {
  if (model.name) return model.name;
  const id = model.id || "";
  return id.includes("/") ? id.slice(id.indexOf("/") + 1) : id;
};

export default function ModelPickerPopup({ open, onSelect }: ModelPickerPopupProps) {
  const { loadModels, currentModel, setCurrentModel } = useApp();
  const [models, setModels] = useState<Array<{ id?: string; name?: string; provider?: string; [key: string]: unknown }>>([]);
  const [query, setQuery] = useState("");
  const [tagMode, setTagMode] = useState<"input" | "output">("input");
  const [tagModeOpen, setTagModeOpen] = useState(false);
  const [inputFilters, setInputFilters] = useState<string[]>([]);
  const [outputFilters, setOutputFilters] = useState<string[]>([]);
  const [isLoading, setIsLoading] = useState(false);

  useEffect(() => {
    if (!open) return;
    setIsLoading(true);
    void loadModels()
      .then(setModels)
      .finally(() => setIsLoading(false));
  }, [open]);

  const filteredModels = useMemo(() => {
    const normalizedQuery = query.toLowerCase();
    const matchingModels = models.filter((model) => {
      const label = `${model.id || ""} ${model.name || ""}`.toLowerCase();
      const matchesQuery = label.includes(normalizedQuery);
      const architecture = (model.architecture || {}) as {
        input_modalities?: string[];
        output_modalities?: string[];
      };
      const inputTypes = architecture.input_modalities || [];
      const outputTypes = architecture.output_modalities || [];
      return matchesQuery
        && inputFilters.every((type) => inputTypes.includes(type))
        && outputFilters.every((type) => outputTypes.includes(type));
    });
    if (query.trim() || inputFilters.length > 0 || outputFilters.length > 0) {
      return matchingModels;
    }

    return [...matchingModels].sort((first, second) => (
      Number((second.id || second.name) === currentModel)
      - Number((first.id || first.name) === currentModel)
    ));
  }, [currentModel, inputFilters, models, outputFilters, query]);

  const modalityTypes = (direction: "input" | "output") => [...new Set(
    models.flatMap((model) => {
      const architecture = model.architecture as { input_modalities?: string[]; output_modalities?: string[] } | undefined;
      return architecture?.[`${direction}_modalities`] || [];
    }),
  )];

  const activeFilters = tagMode === "input" ? inputFilters : outputFilters;
  const setActiveFilters = tagMode === "input" ? setInputFilters : setOutputFilters;
  const toggleFilter = (type: string) => setActiveFilters((current) => (
    current.includes(type)
      ? current.filter((item) => item !== type)
      : [...current, type]
  ));

  return (
    <div className="w-full min-w-0 space-y-4">
      <div className="flex min-w-0 gap-2">
        <Input
          value={query}
          onChange={(event) => setQuery(event.target.value)}
          placeholder="Search models..."
          className="min-w-0 flex-1 rounded-xl border-[#e6dfd2] bg-[#faf8f4]"
        />
      </div>

      <div className="flex min-w-0 items-start gap-2">
        <div className="relative shrink-0">
          <button
            type="button"
            onClick={() => setTagModeOpen((open) => !open)}
            className={`flex items-center gap-1.5 rounded-xl border px-3 py-2 text-[10px] font-semibold uppercase tracking-wide ${tagMode === "input" ? "border-sky-200 bg-sky-50 text-sky-700" : "border-emerald-200 bg-emerald-50 text-emerald-700"}`}
          >
            {tagMode === "input" ? <ArrowDownToLine className="size-3" /> : <ArrowUpFromLine className="size-3" />}
            {tagMode}
            <ChevronDown className={`size-3 transition-transform ${tagModeOpen ? "rotate-180" : ""}`} />
          </button>
          {tagModeOpen && (
            <div className="absolute left-0 top-full z-10 mt-2 grid min-w-28 gap-1 rounded-xl border border-[#e6dfd2] bg-[#fffdf8] p-1 shadow-lg">
              {(["input", "output"] as const).map((mode) => (
                <button
                  key={mode}
                  type="button"
                  onClick={() => { setTagMode(mode); setTagModeOpen(false); }}
                  className="flex items-center gap-2 rounded-lg px-3 py-2 text-left text-[10px] uppercase text-[#665b50] hover:bg-[#f2efff]"
                >
                  {mode === "input" ? <ArrowDownToLine className="size-3" /> : <ArrowUpFromLine className="size-3" />}
                  {mode}
                </button>
              ))}
            </div>
          )}
        </div>
        <div className="flex min-w-0 flex-wrap gap-1.5">
          {modalityTypes(tagMode).map((type) => (
            <button
              key={`${tagMode}-${type}`}
              type="button"
              onClick={() => toggleFilter(type)}
              className={`rounded-full border px-2 py-1 text-[10px] uppercase ${activeFilters.includes(type) ? (tagMode === "input" ? "border-sky-200 bg-sky-50 text-sky-700" : "border-emerald-200 bg-emerald-50 text-emerald-700") : "border-[#e6dfd2] text-[#83786c] hover:bg-[#faf8f4]"}`}
            >
              {type}
            </button>
          ))}
        </div>
      </div>

      <div className="max-h-[60vh] space-y-2 overflow-y-auto">
        {isLoading && <p className="py-6 text-center text-sm text-[#83786c]">Loading models...</p>}
        {!isLoading && filteredModels.length === 0 && (
          <p className="py-6 text-center text-sm text-[#83786c]">No models found.</p>
        )}
        {!isLoading && filteredModels.map((model) => {
          const modelId = model.id || model.name || "";
          const architecture = model.architecture as {
            input_modalities?: string[];
            output_modalities?: string[];
          } | undefined;
          const inputTypes = architecture?.input_modalities || [];
          const outputTypes = architecture?.output_modalities || [];
          return (
           <button
             key={`${model.provider || "provider"}-${modelId}`}
              type="button"
              className={`w-full rounded-xl border px-3 py-3 text-left transition-colors ${
                currentModel === modelId
                  ? "border-[#8b7ac7] bg-[#d8cdfb] text-[#3f345f]"
                  : "border-[#e6dfd2] bg-[#fffdf8] text-[#665b50] hover:border-[#c7b7ff] hover:bg-[#f2efff]"
              }`}
               onClick={() => {
                 setCurrentModel(modelId, model.provider);
                 onSelect();
               }}
            >
              <div className="flex min-w-0 flex-col gap-2 sm:flex-row sm:items-center">
                <div className="min-w-0 flex-1">
                   <div className="flex min-w-0 items-center gap-2">
                      <ProviderIcon provider={model.id} broker={model.provider} size="sm" />
                      <span className="block truncate text-sm font-medium">{displayModelName(model)}</span>
                   </div>
                  {model.name && <span className="block truncate text-xs text-[#83786c]">{model.id}</span>}
                </div>
                <div className="flex min-w-0 flex-wrap gap-1 sm:max-w-[55%] sm:justify-end">
                  {inputTypes.map((type) => (
                    <span key={`input-${type}`} className="rounded-full border border-sky-200 bg-sky-50 px-1.5 py-0.5 text-[9px] uppercase text-sky-700">
                      in:{type}
                    </span>
                  ))}
                  {outputTypes.map((type) => (
                    <span key={`output-${type}`} className="rounded-full border border-emerald-200 bg-emerald-50 px-1.5 py-0.5 text-[9px] uppercase text-emerald-700">
                      out:{type}
                    </span>
                  ))}
                </div>
              </div>
            </button>
          );
        })}
      </div>
    </div>
  );
}
