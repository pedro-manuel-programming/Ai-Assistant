import { useState } from "react";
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
  const [page, setPage] = useState(0);
  const [selectedModel, setSelectedModel] = useState(null);
  const calls = groupCalls(data).reverse();
  const pageCount = Math.max(1, Math.ceil(calls.length / 10));
  const visibleCalls = calls.slice(page * 10, page * 10 + 10);
  const maxTokens = Math.max(
    1,
    ...visibleCalls.map((call) => Math.max(call.input || 0, call.output || 0)),
  );

  return (
    <div className="grid gap-4">
      <div className="flex h-72 items-end gap-2 overflow-x-auto rounded-xl border border-[var(--color-border)] bg-[var(--color-surface)] px-3 pb-3 pt-5 sm:gap-4">
      {visibleCalls.map((call, index) => {
        const Icon = providerIcon(call.model);
        const input = call.input || 0;
        const output = call.output || 0;
        return (
          <div
            key={`${call.model}-${index}`}
            className="flex h-full min-w-14 flex-1 flex-col items-center justify-end gap-2"
          >
            <div className="flex h-full w-full items-end justify-center gap-1">
              {[{ label: "Input", value: input, color: "bg-sky-400" }, { label: "Output", value: output, color: "bg-violet-400" }].map((bar) => (
                <div
                  key={bar.label}
                  className={`relative flex w-1/2 min-w-5 items-start justify-center rounded-t-md ${bar.color} transition-all`}
                  style={{ height: `${Math.max((bar.value / maxTokens) * 100, bar.value ? 8 : 0)}%` }}
                  title={`${bar.label}: ${tokenNumber(bar.value)} tokens`}
                >
                  <span className="absolute -top-5 whitespace-nowrap text-[9px] font-semibold text-[var(--color-text-muted)]">
                    {tokenNumber(bar.value)}
                  </span>
                </div>
              ))}
            </div>
            <div className="text-[9px] text-[var(--color-text-muted)]">#{calls.length - page * 10 - index}</div>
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
      {selectedModel !== null && visibleCalls[selectedModel] && (
        <div className="rounded-lg border border-[var(--color-border)] bg-[var(--color-surface-elevated)] px-3 py-2 text-center text-xs text-[var(--color-text)]">
          {visibleCalls[selectedModel].model}
        </div>
      )}
      <div className="flex items-center justify-between text-xs text-[var(--color-text-muted)]">
        <span>Newest calls first · {Math.min(page * 10 + 1, calls.length)}-{Math.min((page + 1) * 10, calls.length)} of {calls.length}</span>
        {pageCount > 1 && (
          <div className="flex gap-2">
            <button type="button" disabled={page === 0} onClick={() => setPage((value) => value - 1)} className="rounded-lg border border-[var(--color-border)] px-2 py-1 disabled:opacity-40">Newer</button>
            <button type="button" disabled={page >= pageCount - 1} onClick={() => setPage((value) => value + 1)} className="rounded-lg border border-[var(--color-border)] px-2 py-1 disabled:opacity-40">Older</button>
          </div>
        )}
      </div>
    </div>
  );
}
