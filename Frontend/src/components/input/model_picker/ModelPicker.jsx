import { useEffect, useRef, useState } from "react";
import { createPortal } from "react-dom";
import { LuArrowDownToLine, LuArrowUpFromLine, LuBot, LuChevronDown, LuSearch } from "react-icons/lu";
import {
  SiAnthropic,
  SiDeepseek,
  SiGoogle,
  SiHuggingface,
  SiMeta,
  SiMistralai,
  SiPerplexity,
  SiQwen,
  SiX,
} from "react-icons/si";
import { TbBrandOpenai } from "react-icons/tb";

export const MODEL_PATH = "open-ai/open_router";

const modelId = (model) =>
  typeof model === "string" ? model : model?.id || "";

export const providerIcon = (model) => {
  const provider = modelId(model).split("/")[0]?.toLowerCase() || "";
  if (provider.includes("openai")) return TbBrandOpenai;
  if (provider.includes("anthropic")) return SiAnthropic;
  if (provider.includes("google")) return SiGoogle;
  if (provider.includes("meta")) return SiMeta;
  if (provider.includes("mistral")) return SiMistralai;
  if (provider.includes("deepseek")) return SiDeepseek;
  if (provider.includes("qwen")) return SiQwen;
  if (provider.includes("perplexity")) return SiPerplexity;
  if (provider.includes("huggingface")) return SiHuggingface;
  if (provider === "x-ai" || provider === "xai") return SiX;
  return LuBot;
};

export const providerColor = (model) => {
  const provider = modelId(model).split("/")[0]?.toLowerCase() || "";
  if (provider.includes("openai")) return "#10a37f";
  if (provider.includes("anthropic")) return "#d97757";
  if (provider.includes("google")) return "#4285f4";
  if (provider.includes("meta")) return "#0668e1";
  if (provider.includes("mistral")) return "#ff7000";
  if (provider.includes("deepseek")) return "#4d6bfe";
  if (provider.includes("qwen")) return "#615ced";
  if (provider.includes("perplexity")) return "#20b8cd";
  if (provider.includes("huggingface")) return "#ffbd45";
  if (provider === "x-ai" || provider === "xai") return "#9ca3af";
  return "var(--color-text-muted)";
};

const displayModelName = (model) => {
  const id = modelId(model);
  const separator = id.indexOf("/");
  return separator >= 0 ? id.slice(separator + 1) : id;
};

function ModelOption({ model, selected, selectedModelRef, onSelect }) {
  const ProviderIcon = providerIcon(model);
  const inputTypes = model?.architecture?.input_modalities || [];
  const outputTypes = model?.architecture?.output_modalities || [];
  return (
    <button
      type="button"
      onClick={() => onSelect(model)}
      ref={selected ? selectedModelRef : null}
      className={`flex min-w-0 max-w-full items-center gap-2 rounded-lg px-3 py-2 text-left text-xs transition-colors ${selected ? "bg-[var(--color-surface-hover)] text-[var(--color-text)]" : "text-[var(--color-text-muted)] hover:bg-[var(--color-surface-hover)] hover:text-[var(--color-text)]"}`}
    >
      <ProviderIcon
        className="h-3.5 w-3.5 shrink-0"
        style={{ color: providerColor(model) }}
        aria-hidden="true"
      />
      <span className="min-w-0 flex-1 truncate">{displayModelName(model)}</span>
      <span className="hidden shrink-0 gap-1 sm:flex">
        {inputTypes.map((type) => (
          <span
            key={`in-${type}`}
            className="rounded-full border border-sky-400/30 bg-sky-400/10 px-1.5 py-0.5 text-[9px] uppercase text-sky-300"
          >
            in:{type}
          </span>
        ))}
        {outputTypes.map((type) => (
          <span
            key={`out-${type}`}
            className="rounded-full border border-emerald-400/30 bg-emerald-400/10 px-1.5 py-0.5 text-[9px] uppercase text-emerald-300"
          >
            out:{type}
          </span>
        ))}
      </span>
    </button>
  );
}

export default function ModelPicker({ api, localData, onError, value, onChange, requiredOutputModality, variant = "icon", listModels }) {
  const [models, setModels] = useState([]);
  const [loading, setLoading] = useState(true);
  const [open, setOpen] = useState(false);
  const [query, setQuery] = useState("");
  const [inputFilters, setInputFilters] = useState([]);
  const [outputFilters, setOutputFilters] = useState([]);
  const [tagMode, setTagMode] = useState("input");
  const [tagModeOpen, setTagModeOpen] = useState(false);
  const selectedModelRef = useRef(null);
  const pickerRef = useRef(null);
  const modalRef = useRef(null);

  useEffect(() => {
    let active = true;
    const loadModels = listModels || ((params) => api.llm.listModels(params));
    loadModels({ path: MODEL_PATH })
      .then((nextModels) => {
        if (!active) return;
        setModels(nextModels);
        if (value === undefined && !localData.currentModel && nextModels[0])
          localData.setCurrentModel(modelId(nextModels[0]));
      })
      .catch((error) => onError?.(error.message))
      .finally(() => active && setLoading(false));
    return () => {
      active = false;
    };
  }, [api, listModels, localData, onError, value]);

  const selectedModel = value ?? localData.currentModel;

  useEffect(() => {
    if (open) {
      selectedModelRef.current?.scrollIntoView({ block: "nearest" });
      selectedModelRef.current?.focus();
    }
  }, [open, selectedModel]);

  useEffect(() => {
    if (!open) return undefined;
    const closeOnOutsideClick = (event) => {
       if (!pickerRef.current?.contains(event.target) && !modalRef.current?.contains(event.target)) setOpen(false);
    };
    document.addEventListener("pointerdown", closeOnOutsideClick);
    return () =>
      document.removeEventListener("pointerdown", closeOnOutsideClick);
  }, [open]);

  const selectModel = (model) => {
    const nextModel = modelId(model);
    if (onChange) onChange(nextModel);
    else localData.setCurrentModel(nextModel);
    setQuery("");
    setOpen(false);
  };

  const SelectedProviderIcon = providerIcon(selectedModel);
  const wide = variant === "wide";
  const matchesQuery = (model) =>
    displayModelName(model).toLowerCase().includes(query.trim().toLowerCase());
  const modalityTypes = (model, direction) =>
    model?.architecture?.[`${direction}_modalities`] || [];
  const matchesFilters = (model) =>
    (!requiredOutputModality || modalityTypes(model, "output").includes(requiredOutputModality)) &&
    inputFilters.every((type) =>
      modalityTypes(model, "input").includes(type),
    ) &&
    outputFilters.every((type) =>
      modalityTypes(model, "output").includes(type),
    );
  const toggleFilter = (type, setFilters) =>
    setFilters((current) =>
      current.includes(type)
        ? current.filter((item) => item !== type)
        : [...current, type],
    );
  const visibleModels = models.filter(
    (model) => matchesQuery(model) && matchesFilters(model),
  );
  const hasModalityFilters = inputFilters.length > 0 || outputFilters.length > 0;
  const inputTypes = [
    ...new Set(models.flatMap((model) => modalityTypes(model, "input"))),
  ];
  const outputTypes = [
    ...new Set(models.flatMap((model) => modalityTypes(model, "output"))),
  ];

  return (
    <div ref={pickerRef} className={`model-picker relative shrink-0 ${wide ? "w-full" : ""}`}>
      <button
        type="button"
        onClick={() => setOpen((value) => !value)}
        disabled={loading || models.length === 0}
        title={selectedModel || "Select model"}
        aria-label={selectedModel || "Select model"}
         className={`flex h-10 items-center rounded-xl border border-[var(--color-border)] bg-[var(--color-surface)] text-left text-xs text-[var(--color-text-muted)] transition-colors hover:border-[var(--color-accent)]/50 hover:bg-[var(--color-surface-hover)] hover:text-[var(--color-text)] disabled:opacity-50 ${wide ? "w-full min-w-0 justify-start gap-2 px-3" : "w-9 justify-center border-0 bg-transparent p-0"}`}
      >
        <SelectedProviderIcon
          className="h-5 w-5 shrink-0"
          style={{ color: providerColor(selectedModel) }}
          aria-hidden="true"
        />
        {wide && (
          <span className="min-w-0 truncate">{selectedModel || "Select model"}</span>
        )}
      </button>
      {open && createPortal(
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-[var(--color-overlay)] p-4"
          onMouseDown={(event) =>
            event.target === event.currentTarget && setOpen(false)
          }
        >
          <div
            ref={modalRef}
            className="wave-popup grid h-[min(680px,calc(100vh-2rem))] w-full max-w-3xl gap-4 overflow-hidden rounded-2xl border border-[var(--color-border)] bg-[var(--color-surface)] p-5 shadow-2xl"
            onMouseDown={(event) => event.stopPropagation()}
          >
            <div className="flex items-center justify-between">
              <div>
                <p className="text-xs font-semibold uppercase tracking-wider text-[var(--color-accent)]">
                  Model selector
                </p>
                <h2 className="mt-1 text-xl font-semibold text-[var(--color-text)]">
                  Choose a model
                </h2>
              </div>
              <button
                type="button"
                onClick={() => setOpen(false)}
                aria-label="Close model selector"
                className="text-xl text-[var(--color-text-muted)] hover:text-[var(--color-text)]"
              >
                ×
              </button>
            </div>
            <label className="flex items-center gap-2 rounded-xl border border-[var(--color-border)] bg-[var(--color-surface-elevated)] px-3">
              <LuSearch
                className="h-4 w-4 shrink-0 text-[var(--color-text-muted)]"
                aria-hidden="true"
              />
              <input
                autoFocus
                value={query}
                onChange={(event) => setQuery(event.target.value)}
                placeholder="Search models"
                className="min-w-0 flex-1 bg-transparent py-3 text-sm text-[var(--color-text)] outline-none placeholder:text-[var(--color-text-muted)]"
              />
            </label>
            <div className="flex items-center gap-2">
              <div className="relative shrink-0"><button type="button" onClick={() => setTagModeOpen(open => !open)} className={`flex items-center gap-1.5 rounded-xl border px-3 py-2 text-[10px] font-semibold uppercase tracking-wider ${tagMode === "input" ? "border-sky-400/40 bg-sky-400/10 text-sky-300" : "border-emerald-400/40 bg-emerald-400/10 text-emerald-300"}`}>{tagMode === "input" ? <LuArrowDownToLine className="h-3 w-3" /> : <LuArrowUpFromLine className="h-3 w-3" />}{tagMode}<LuChevronDown className={`h-3 w-3 transition-transform ${tagModeOpen ? "rotate-180" : ""}`} /></button>{tagModeOpen && <div className="absolute left-0 top-full z-10 mt-2 grid min-w-28 gap-1 rounded-xl border border-[var(--color-border)] bg-[var(--color-surface)] p-1 shadow-xl"><button type="button" onClick={() => { setTagMode("input"); setTagModeOpen(false); }} className="flex items-center gap-2 rounded-lg px-3 py-2 text-left text-[10px] uppercase text-sky-300 hover:bg-[var(--color-surface-hover)]"><LuArrowDownToLine className="h-3 w-3" />Input</button><button type="button" onClick={() => { setTagMode("output"); setTagModeOpen(false); }} className="flex items-center gap-2 rounded-lg px-3 py-2 text-left text-[10px] uppercase text-emerald-300 hover:bg-[var(--color-surface-hover)]"><LuArrowUpFromLine className="h-3 w-3" />Output</button></div>}</div>
              <div className="flex min-w-0 flex-wrap gap-1.5">{(tagMode === "input" ? inputTypes : outputTypes).map(type => { const selected = tagMode === "input" ? inputFilters.includes(type) : outputFilters.includes(type); return <button key={`${tagMode}-${type}`} type="button" onClick={() => toggleFilter(type, tagMode === "input" ? setInputFilters : setOutputFilters)} className={`rounded-full border px-2 py-1 text-[10px] uppercase ${selected ? (tagMode === "input" ? "border-sky-400/50 bg-sky-400/15 text-sky-300" : "border-emerald-400/50 bg-emerald-400/15 text-emerald-300") : "border-[var(--color-border)] text-[var(--color-text-muted)]"}`}>{type}</button>; })}</div>
            </div>
            <div className="min-h-0 overflow-y-auto border-t border-[var(--color-border)] pt-3">
              {!hasModalityFilters && <ModelSection label="Current">
                {selectedModel &&
                  matchesQuery(selectedModel) && (
                    <ModelOption
                      model={
                        models.find(
                          (model) => modelId(model) === selectedModel,
                        ) || selectedModel
                      }
                      selected
                      selectedModelRef={selectedModelRef}
                      onSelect={selectModel}
                    />
                  )}
              </ModelSection>}
              {!hasModalityFilters && <ModelSection label="Recent">
                {localData.recentModels
                  .filter(
                    (model) =>
                      modelId(model) !== selectedModel &&
                      visibleModels.some(
                        (item) => modelId(item) === modelId(model),
                      ),
                  )
                  .map((model) => (
                    <ModelOption
                      key={modelId(model)}
                      model={
                        models.find(
                          (item) => modelId(item) === modelId(model),
                        ) || model
                      }
                      selectedModelRef={selectedModelRef}
                      onSelect={selectModel}
                    />
                  ))}
              </ModelSection>}
              <ModelSection label="All models">
                {visibleModels
                  .filter(
                    (model) =>
                      modelId(model) !== selectedModel &&
                      !localData.recentModels.includes(modelId(model)),
                  )
                  .map((model) => (
                    <ModelOption
                      key={modelId(model)}
                      model={model}
                      selectedModelRef={selectedModelRef}
                      onSelect={selectModel}
                    />
                  ))}
              </ModelSection>
            </div>
          </div>
        </div>,
        document.body,
      )}
    </div>
  );
}

function ModelSection({ label, children }) {
  return (
    <section className="grid gap-1">
      <span className="px-3 py-1 text-[10px] font-semibold uppercase tracking-wider text-[var(--color-text-muted)]">
        {label}
      </span>
      {children || (
        <span className="px-3 py-1 text-xs text-[var(--color-text-muted)]">
          No models
        </span>
      )}
    </section>
  );
}
