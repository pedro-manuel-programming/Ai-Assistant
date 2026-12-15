import { useEffect, useState } from "react";
import { LuSparkles, LuWrench } from "react-icons/lu";
import ModelPicker from "../../../../input/model_picker/ModelPicker.jsx";

export default function NativeToolsPanel({ api, localData, tools = [], onSaveModel }) {
  const [models, setModels] = useState(() => Object.fromEntries(
    tools.map((tool) => [tool.id, tool.parameters?.find((parameter) => parameter.name === "model")?.value || ""]),
  ));
  const [error, setError] = useState("");

  useEffect(() => {
    setModels(Object.fromEntries(
      tools.map((tool) => [tool.id, tool.parameters?.find((parameter) => parameter.name === "model")?.value || ""]),
    ));
  }, [tools]);

  const saveModel = async (tool, value) => {
    const parameter = tool.parameters?.find((item) => item.name === "model");
    if (!parameter || !onSaveModel) return;
    setError("");
    try {
      await onSaveModel(tool, parameter, value);
    } catch (cause) {
      setError(cause.message);
    }
  };
  return (
    <div className="grid min-h-full content-start gap-5">
      <div>
        <div className="flex items-center gap-3">
          <LuWrench className="h-8 w-8 text-[var(--color-accent)]" aria-hidden="true" />
          <h1 className="text-3xl font-semibold uppercase tracking-tight text-[var(--color-text)]">
            Native-Tools
          </h1>
        </div>
        <p className="mt-2 text-sm text-[var(--color-text-muted)]">
          Built-in tools available to every lab and user.
        </p>
      </div>
      {error && <p className="text-sm text-[var(--color-danger)]">{error}</p>}
      {tools.map((tool) => (
        <div key={tool.name} className="grid gap-5 rounded-2xl border border-[var(--color-border)] bg-[var(--color-surface-elevated)] p-5">
          <div className="flex items-start gap-3">
            <div className="grid h-10 w-10 shrink-0 place-items-center rounded-xl bg-[var(--color-accent)]/10 text-[var(--color-accent)]">
              <LuSparkles className="h-5 w-5" aria-hidden="true" />
            </div>
            <div className="min-w-0">
              <p className="text-sm font-semibold text-[var(--color-text)]">{tool.name}</p>
              <p className="mt-1 max-w-2xl text-sm leading-6 text-[var(--color-text-muted)]">{tool.description}</p>
            </div>
          </div>
          {tool.parameters?.some((parameter) => parameter.name === "model") && (
          <div className="grid max-w-2xl gap-2 border-t border-[var(--color-border)] pt-4">
            <div>
              <p className="text-xs font-semibold uppercase tracking-wider text-[var(--color-text)]">
                Default image model
              </p>
              <p className="mt-1 text-xs text-[var(--color-text-muted)]">
                Used when the tool receives <code className="text-[var(--color-accent)]">model: default</code>.
              </p>
            </div>
            <div className="mt-1">
                <ModelPicker
                  api={api}
                  localData={localData}
                  value={models[tool.id] || ""}
                  onChange={(value) => {
                    setModels((current) => ({ ...current, [tool.id]: value }));
                    void saveModel(tool, value);
                  }}
                  onError={setError}
                  requiredOutputModality="image"
                  variant="wide"
                />
            </div>
            <p className="text-[10px] font-semibold uppercase tracking-wider text-[var(--color-accent)]">Always available</p>
          </div>
          )}
        </div>
      ))}
    </div>
  );
}
