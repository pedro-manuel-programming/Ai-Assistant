import { useEffect, useRef, useState } from "react";
import { LuBot, LuSearch } from "react-icons/lu";
import { SiAnthropic, SiDeepseek, SiGoogle, SiHuggingface, SiMeta, SiMistralai, SiPerplexity, SiQwen, SiX } from "react-icons/si";
import { TbBrandOpenai } from "react-icons/tb";

export const MODEL_PATH = "open-ai/open_router";

const providerIcon = model => {
  const provider = model?.split("/")[0]?.toLowerCase() || "";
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

const providerColor = model => {
  const provider = model?.split("/")[0]?.toLowerCase() || "";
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

const displayModelName = model => {
  const separator = model?.indexOf("/");
  return separator >= 0 ? model.slice(separator + 1) : model;
};

function ModelOption({ model, selected, selectedModelRef, onSelect }) {
  const ProviderIcon = providerIcon(model);
  return (
    <button
      type="button"
      onClick={() => onSelect(model)}
      ref={selected ? selectedModelRef : null}
      className={`flex min-w-0 max-w-full items-center gap-2 rounded-lg px-3 py-2 text-left text-xs transition-colors ${selected ? "bg-[var(--color-surface-hover)] text-[var(--color-text)]" : "text-[var(--color-text-muted)] hover:bg-[var(--color-surface-hover)] hover:text-[var(--color-text)]"}`}
    >
      <ProviderIcon className="h-3.5 w-3.5 shrink-0" style={{ color: providerColor(model) }} aria-hidden="true" />
      <span className="min-w-0 truncate">{displayModelName(model)}</span>
    </button>
  );
}

export default function ModelPicker({ api, localData, onError }) {
  const [models, setModels] = useState([]);
  const [loading, setLoading] = useState(true);
  const [open, setOpen] = useState(false);
  const [query, setQuery] = useState("");
  const selectedModelRef = useRef(null);
  const pickerRef = useRef(null);

  useEffect(() => {
    let active = true;
    api.llm.listModels({ path: MODEL_PATH })
      .then(nextModels => {
        if (!active) return;
        setModels(nextModels);
        if (!localData.currentModel && nextModels[0]) localData.setCurrentModel(nextModels[0]);
      })
      .catch(error => onError?.(error.message))
      .finally(() => active && setLoading(false));
    return () => { active = false; };
  }, [api, localData, onError]);

  useEffect(() => {
    if (open) {
      selectedModelRef.current?.scrollIntoView({ block: "nearest" });
      selectedModelRef.current?.focus();
    }
  }, [open, localData.currentModel]);

  useEffect(() => {
    if (!open) return undefined;
    const closeOnOutsideClick = event => {
      if (!pickerRef.current?.contains(event.target)) setOpen(false);
    };
    document.addEventListener("pointerdown", closeOnOutsideClick);
    return () => document.removeEventListener("pointerdown", closeOnOutsideClick);
  }, [open]);

  const selectModel = model => {
    localData.setCurrentModel(model);
    setQuery("");
    setOpen(false);
  };

  const SelectedProviderIcon = providerIcon(localData.currentModel);
  const matchesQuery = model => displayModelName(model).toLowerCase().includes(query.trim().toLowerCase());
  const visibleModels = models.filter(matchesQuery);

  return (
    <div ref={pickerRef} className="model-picker relative shrink-0">
      <button
        type="button"
        onClick={() => setOpen(value => !value)}
        disabled={loading || models.length === 0}
        title={localData.currentModel || "Select model"}
        aria-label={localData.currentModel || "Select model"}
        className="flex h-9 w-9 items-center justify-center rounded-xl p-0 text-left text-xs text-[var(--color-text-muted)] transition-colors hover:bg-[var(--color-surface-hover)] hover:text-[var(--color-text)] disabled:opacity-50"
      >
        <SelectedProviderIcon className="h-5 w-5 shrink-0" style={{ color: providerColor(localData.currentModel) }} aria-hidden="true" />
      </button>
      {open && <div className="absolute bottom-full left-0 z-50 mb-2 grid max-h-64 w-64 gap-2 overflow-x-hidden overflow-y-auto rounded-xl border border-[var(--color-border)] bg-[var(--color-surface)] p-2 shadow-xl">
        <label className="flex items-center gap-2 rounded-lg border border-[var(--color-border)] bg-[var(--color-surface-elevated)] px-2">
          <LuSearch className="h-3.5 w-3.5 shrink-0 text-[var(--color-text-muted)]" aria-hidden="true" />
          <input autoFocus value={query} onChange={event => setQuery(event.target.value)} placeholder="Search models" className="min-w-0 flex-1 bg-transparent py-2 text-xs text-[var(--color-text)] outline-none placeholder:text-[var(--color-text-muted)]" />
        </label>
        <ModelSection label="Current">
          {localData.currentModel && matchesQuery(localData.currentModel) && <ModelOption model={localData.currentModel} selected selectedModelRef={selectedModelRef} onSelect={selectModel} />}
        </ModelSection>
        <ModelSection label="Recent">
          {localData.recentModels.filter(model => model !== localData.currentModel && visibleModels.includes(model)).map(model => (
            <ModelOption key={model} model={model} selectedModelRef={selectedModelRef} onSelect={selectModel} />
          ))}
        </ModelSection>
        <ModelSection label="All models">
          {visibleModels.filter(model => model !== localData.currentModel && !localData.recentModels.includes(model)).map(model => (
            <ModelOption key={model} model={model} selectedModelRef={selectedModelRef} onSelect={selectModel} />
          ))}
        </ModelSection>
      </div>}
    </div>
  );
}

function ModelSection({ label, children }) {
  return (
    <section className="grid gap-1">
      <span className="px-3 py-1 text-[10px] font-semibold uppercase tracking-wider text-[var(--color-text-muted)]">{label}</span>
      {children || <span className="px-3 py-1 text-xs text-[var(--color-text-muted)]">No models</span>}
    </section>
  );
}
