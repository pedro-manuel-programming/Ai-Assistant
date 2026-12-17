import { useRef, useState } from "react";
import { LuChevronLeft, LuChevronRight } from "react-icons/lu";
import { providerColor, providerIcon } from "../model_picker/ModelPicker.jsx";

const tokenNumber = (value) => Number(value || 0).toLocaleString();

function groupCalls(data) {
  const calls = [];
  [...data]
    .sort((left, right) => (left.id || 0) - (right.id || 0))
    .forEach((item) => {
      const previous = calls.at(-1);
      if (previous && previous.model === item.model && !previous[item.tokenType]) {
        previous[item.tokenType] = item.tokens;
      } else {
        calls.push({
          model: item.model || "Unknown model",
          [item.tokenType]: item.tokens,
        });
      }
    });
  return calls;
}

export default function UsageChart({ data }) {
  const [selectedModel, setSelectedModel] = useState(null);
  const chartRef = useRef(null);
  const calls = groupCalls(data).reverse();
  const maxTokens = Math.max(
    1,
    ...calls.map((call) => Math.max(call.input || 0, call.output || 0)),
  );

  return (
    <div className="grid min-w-0 w-full gap-4">
      <div className="relative min-w-0 w-full h-72 overflow-visible rounded-xl border border-[var(--color-border)] bg-[var(--color-surface)]">
      <div ref={chartRef} className="usage-chart min-w-0 w-full flex h-full items-end gap-2 overflow-x-auto px-3 pb-3 pt-5 sm:gap-4">
      {calls.map((call, index) => {
        const Icon = providerIcon(call.model);
        const input = call.input || 0;
        const output = call.output || 0;
        return (
          <div
            key={`${call.model}-${index}`}
            className="flex h-full min-w-14 flex-none flex-col items-center justify-end gap-2 sm:min-w-20"
          >
            <div className="flex h-full w-full items-end justify-center gap-1">
              {[{ label: "Input", value: input, color: "bg-sky-400" }, { label: "Output", value: output, color: "bg-violet-400" }].map((bar) => (
                <div
                  key={bar.label}
                  className={`relative flex max-h-48 w-1/2 min-w-5 items-start justify-center rounded-t-md ${bar.color} transition-all`}
                  style={{ height: `${Math.max((bar.value / maxTokens) * 100, bar.value ? 8 : 0)}%` }}
                  title={`${bar.label}: ${tokenNumber(bar.value)} tokens`}
                >
                  <span className="absolute -top-5 whitespace-nowrap text-[9px] font-semibold text-[var(--color-text-muted)]">
                    {tokenNumber(bar.value)}
                  </span>
                </div>
              ))}
            </div>
            <div className="text-[9px] text-[var(--color-text-muted)]">#{calls.length - index}</div>
            <div className="flex justify-center">
              <span
                className="grid h-8 w-8 cursor-pointer place-items-center rounded-full border border-[var(--color-border)] bg-[var(--color-surface)]"
                title={call.model}
                aria-label={call.model}
                role="button"
                tabIndex={0}
                onClick={() => setSelectedModel(selectedModel === index ? null : index)}
                onKeyDown={(event) => {
                  if (event.key === "Enter" || event.key === " ") {
                    event.preventDefault();
                    setSelectedModel(selectedModel === index ? null : index);
                  }
                }}
              >
                <Icon className="h-4 w-4" style={{ color: providerColor(call.model) }} aria-hidden="true" />
              </span>
            </div>
          </div>
        );
      })}
      </div>
        {calls.length > 10 && (
          <>
            <button type="button" aria-label="Show newer calls" title="Show newer calls" onClick={() => chartRef.current?.scrollBy({ left: -chartRef.current.clientWidth, behavior: "smooth" })} className="absolute -left-4 top-1/2 z-10 grid h-8 w-8 -translate-y-1/2 place-items-center rounded-lg border border-white/20 bg-black/10 text-[var(--color-text)] backdrop-blur-md transition-colors hover:bg-black/25">
              <LuChevronLeft className="h-4 w-4" aria-hidden="true" />
            </button>
            <button type="button" aria-label="Show older calls" title="Show older calls" onClick={() => chartRef.current?.scrollBy({ left: chartRef.current.clientWidth, behavior: "smooth" })} className="absolute -right-4 top-1/2 z-10 grid h-8 w-8 -translate-y-1/2 place-items-center rounded-lg border border-white/20 bg-black/10 text-[var(--color-text)] backdrop-blur-md transition-colors hover:bg-black/25">
              <LuChevronRight className="h-4 w-4" aria-hidden="true" />
            </button>
          </>
        )}
      </div>
      {selectedModel !== null && calls[selectedModel] && (
        <div className="rounded-lg border border-[var(--color-border)] bg-[var(--color-surface-elevated)] px-3 py-2 text-center text-xs text-[var(--color-text)]">
          {calls[selectedModel].model}
        </div>
      )}
      <div className="flex justify-center gap-5 text-xs text-[var(--color-text-muted)]">
        <span className="inline-flex items-center gap-1.5">
          <span className="h-2.5 w-2.5 rounded-sm bg-sky-400" aria-hidden="true" />
          Input tokens
        </span>
        <span className="inline-flex items-center gap-1.5">
          <span className="h-2.5 w-2.5 rounded-sm bg-violet-400" aria-hidden="true" />
          Output tokens
        </span>
      </div>
      <div className="flex items-center justify-between text-xs text-[var(--color-text-muted)]">
        <span>Newest calls first · Scroll horizontally to view all {calls.length} calls</span>
      </div>
    </div>
  );
}
