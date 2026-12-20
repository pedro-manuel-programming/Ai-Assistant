import { useState } from "react";
import {
  LuFileText,
  LuLayers3,
  LuSlidersHorizontal,
  LuSparkles,
  LuX,
  LuBookOpen,
} from "react-icons/lu";
import McpSettingsPanel from "../settings_popup/settings/mcp_settings_panel/McpSettingsPanel.jsx";
import SettingsNavigation from "../settings_popup/settings/settings_navigation/SettingsNavigation.jsx";
import useSettingsLogic from "../settings_popup/settings/use_settings_logic/useSettingsLogic.js";
import ModelPicker from "../../input/model_picker/ModelPicker.jsx";
import NativeToolsPanel from "../settings_popup/settings/native_tools_panel/NativeToolsPanel.jsx";
import SkillsPanel from "../settings_popup/settings/skills_panel/SkillsPanel.jsx";

const displayLabName = (name) =>
  name ? name.charAt(0).toUpperCase() + name.slice(1) : "Lab settings";

export default function LabSettingsPopup({
  api,
  userId,
  email,
  userData,
  localData,
  lab,
  onSave,
  onClose,
}) {
  const [name, setName] = useState(lab.name || "");
  const [description, setDescription] = useState(lab.description || "");
  const [documentsUrlUploader, setDocumentsUrlUploader] = useState(
    lab.documentsUrlUploader || "",
  );
  const [documentsUrlDownloader, setDocumentsUrlDownloader] = useState(
    lab.documentsUrlDownloader || "",
  );
  const [chatNameNominator, setChatNameNominator] = useState(
    lab.chatNameNominator || "",
  );
  const [defaultContextDecisionPruning, setDefaultContextDecisionPruning] = useState(
    lab.defaultContextDecisionPruning === true,
  );
  const [defaultToolDecisionPruning, setDefaultToolDecisionPruning] = useState(
    lab.defaultToolDecisionPruning === true,
  );
  const [defaultSkillDecisionPruning, setDefaultSkillDecisionPruning] = useState(
    lab.defaultSkillDecisionPruning === true,
  );
  const [defaultDecisionModel, setDefaultDecisionModel] = useState(
    lab.defaultToolDecisionModel || lab.defaultContextDecisionModel || "typesafe/jev-1.14",
  );
  const [defaultDecisionThreshold, setDefaultDecisionThreshold] = useState(
    Number(lab.defaultDecisionThreshold ?? 0.5),
  );
  const [defaultSkillDecisionModel, setDefaultSkillDecisionModel] = useState(lab.defaultSkillDecisionModel || "typesafe/jev-1.14");
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState("");
  const state = useSettingsLogic({
    api,
    email,
    userId,
    userData,
    onClose,
    initialPanel: "general",
    profileSettingsId: lab.id,
  });
  const items = [
    {
      value: "general",
      label: "General",
      description: "Lab identity",
      Icon: LuSlidersHorizontal,
    },
    {
      value: "documents",
      label: "Documents",
      description: "Document uploads",
      Icon: LuFileText,
    },
    {
      value: "optimizations",
      label: "Optimizations",
      description: "Context and tools",
      Icon: LuSparkles,
    },
    {
      value: "tools",
      label: lab.name?.toLowerCase() === "default" ? "Install MCP" : "MCP",
      description: lab.name?.toLowerCase() === "default" ? "Install MCP servers and tools" : "MCP servers and tools",
      Icon: LuLayers3,
    },
    {
      value: "native-tools",
      label: "Native-Tools",
      description: "Built-in tools available everywhere",
      Icon: LuSparkles,
    },
    {
      value: "skills",
      label: "Skills",
      description: "Reusable model instructions",
      Icon: LuBookOpen,
    },
  ];

  const save = async (event) => {
    event.preventDefault();
    setSaving(true);
    setError("");
    try {
      const updated = await api.profileSettings.update(userId, lab.id, {
        name: name.trim(),
        description: description.trim() || null,
        documents_url_uploader: documentsUrlUploader.trim() || null,
        documents_url_downloader: documentsUrlDownloader.trim() || null,
        chat_name_nominator: chatNameNominator.trim() || null,
        default_context_decision_pruning: defaultContextDecisionPruning,
        default_tool_decision_pruning: defaultToolDecisionPruning,
        default_skill_decision_pruning: defaultSkillDecisionPruning,
         default_context_decision_model: defaultDecisionModel,
         default_tool_decision_model: defaultDecisionModel,
         default_decision_threshold: defaultDecisionThreshold,
        default_skill_decision_model: defaultSkillDecisionModel,
      });
      onSave(updated);
      onClose();
    } catch (cause) {
      setError(cause.message);
    } finally {
      setSaving(false);
    }
  };

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center bg-[var(--color-overlay)] p-4"
      onMouseDown={(event) => event.target === event.currentTarget && onClose()}
    >
      <section
        className="wave-popup relative grid h-[min(720px,calc(100vh-2rem))] w-full max-w-5xl overflow-hidden rounded-2xl border border-[var(--color-border)] bg-[var(--color-surface)] shadow-2xl"
        onMouseDown={(event) => event.stopPropagation()}
      >
        <header className="absolute right-5 top-5 z-10">
          <button
            type="button"
            onClick={onClose}
            aria-label="Close lab settings"
            className="grid h-8 w-8 place-items-center rounded-lg text-[var(--color-text-muted)] hover:bg-[var(--color-surface-hover)]"
          >
            <LuX className="h-4 w-4" />
          </button>
        </header>
        <SettingsNavigation
          title={displayLabName(lab.name)}
          subtitle="Configure this lab"
          activePath={state.panel}
          items={items}
          onNavigate={state.setPanel}
        >
          <div className="grid gap-5">
            <nav
              className="flex items-center gap-2 text-sm font-semibold"
              aria-label="Lab settings path"
            >
              <button
                type="button"
                onClick={() => state.setPanel("general")}
                className="text-[var(--color-text-muted)] hover:text-[var(--color-text)]"
              >
                {displayLabName(lab.name)}
              </button>
              <span className="text-[var(--color-text-muted)]">/</span>
              {state.panel === "tools" && state.selectedMcpId ? (
                <>
                  <button
                    type="button"
                    onClick={() => {
                      state.setSelectedMcpId(null);
                      state.setTools([]);
                    }}
                    className="text-[var(--color-text-muted)] hover:text-[var(--color-text)]"
                  >
                    MCP
                  </button>
                  <span className="text-[var(--color-text-muted)]">/</span>
                  <span className="truncate text-[var(--color-accent)]">
                    {
                      state.mcps.find((mcp) => mcp.id === state.selectedMcpId)
                        ?.name
                    }
                  </span>
                </>
              ) : (
                <span className="text-[var(--color-accent)]">
                  {state.panel === "general"
                    ? "General"
                    : state.panel === "documents"
                      ? "Documents"
                    : state.panel === "native-tools"
                        ? "Native-Tools"
                      : state.panel === "optimizations"
                        ? "Optimizations"
                      : "MCP"}
                </span>
              )}
            </nav>
            {(state.panel === "general" || state.panel === "documents") && (
              <div>
                <p className="text-xs font-semibold uppercase tracking-wider text-[var(--color-accent)]">
                  Lab settings
                </p>
                <h2 className="mt-1 text-2xl font-semibold text-[var(--color-text)]">
                  {state.panel === "general"
                    ? "General"
                    : state.panel === "documents"
                      ? "Documents"
                      : state.panel === "native-tools"
                        ? "Native-Tools"
                      : "MCP"}
                </h2>
                <p className="mt-2 text-sm text-[var(--color-text-muted)]">
                  Configure the current lab profile.
                </p>
              </div>
            )}
            {state.panel === "general" && (
              <form
                onSubmit={save}
                className="grid gap-4 rounded-xl border border-[var(--color-border)] bg-[var(--color-surface-elevated)] p-4"
              >
                <label className="grid gap-1.5 text-xs font-semibold text-[var(--color-text-muted)]">
                  Lab name
                  <input
                    value={name}
                    onChange={(event) => setName(event.target.value)}
                    required
                    className="rounded-lg border border-[var(--color-border)] bg-[var(--color-surface)] p-2 text-sm text-[var(--color-text)]"
                  />
                </label>
                <label className="grid gap-1.5 text-xs font-semibold text-[var(--color-text-muted)]">
                  Description
                  <textarea
                    value={description}
                    onChange={(event) => setDescription(event.target.value)}
                    rows={5}
                    className="resize-none rounded-lg border border-[var(--color-border)] bg-[var(--color-surface)] p-2 text-sm text-[var(--color-text)]"
                  />
                </label>
                <label className="grid gap-1.5 text-xs font-semibold text-[var(--color-text-muted)]">
                  Chat name nominator model
                  <ModelPicker
                    api={api}
                    localData={localData}
                    value={chatNameNominator || undefined}
                    onChange={setChatNameNominator}
                    onError={setError}
                    variant="wide"
                  />
                </label>
                <p className="text-xs text-[var(--color-text-muted)]">
                  This model creates a short title when a new chat starts.
                </p>
                {error && (
                  <p className="text-sm text-[var(--color-danger)]">{error}</p>
                )}
                <div className="flex justify-end">
                  <button
                    type="submit"
                    disabled={saving}
                    className="rounded-lg bg-[var(--color-accent)] px-4 py-2 text-sm text-white"
                  >
                    {saving ? "Saving..." : "Save changes"}
                  </button>
                </div>
              </form>
            )}
            {state.panel === "optimizations" && (
              <form onSubmit={save} className="grid gap-4 rounded-xl border border-[var(--color-border)] bg-[var(--color-surface-elevated)] p-4">
                <div>
                  <p className="text-xs font-semibold uppercase tracking-wider text-[var(--color-accent)]">Lab settings</p>
                  <h2 className="mt-1 text-2xl font-semibold text-[var(--color-text)]">Optimizations</h2>
                  <p className="mt-2 text-sm text-[var(--color-text-muted)]">Choose the optimization defaults inherited by new chats.</p>
                </div>
                <label className="flex items-start gap-3 rounded-lg border border-[var(--color-border)] p-3 text-sm text-[var(--color-text)]">
                  <input type="checkbox" checked={defaultContextDecisionPruning} onChange={(event) => setDefaultContextDecisionPruning(event.target.checked)} className="mt-0.5 accent-[var(--color-accent)]" />
                  <span><span className="block font-medium">Prune chat context by default</span><span className="mt-1 block text-xs text-[var(--color-text-muted)]">Use the Decisions model to select relevant history for new chats.</span></span>
                </label>
                 <label className="grid gap-1.5 text-xs font-semibold text-[var(--color-text-muted)]">
                   Decisions model
                   <ModelPicker api={api} localData={localData} value={defaultDecisionModel} onChange={setDefaultDecisionModel} onError={setError} listModels={api.decisions.listModels} variant="wide" />
                   <span className="text-xs font-normal text-[var(--color-text-muted)]">Used for combined tool and chat-context pruning.</span>
                 </label>
                 <label className="grid gap-2 text-xs font-semibold text-[var(--color-text-muted)]">
                   Decision threshold: {Math.round(defaultDecisionThreshold * 100)}%
                   <input
                     type="range"
                     min="0.5"
                     max="0.95"
                     step="0.01"
                     value={defaultDecisionThreshold}
                     onChange={(event) => setDefaultDecisionThreshold(Number(event.target.value))}
                     className="accent-[var(--color-accent)]"
                   />
                   <span className="text-xs font-normal text-[var(--color-text-muted)]">Higher values require more confidence before selecting a tool or history block.</span>
                 </label>
                 <label className="grid gap-1.5 text-xs font-semibold text-[var(--color-text-muted)]">
                   Skill pruning decision model
                   <ModelPicker api={api} localData={localData} value={defaultSkillDecisionModel} onChange={setDefaultSkillDecisionModel} onError={setError} listModels={api.decisions.listModels} variant="wide" />
                 </label>
                 <label className="flex items-start gap-3 rounded-lg border border-[var(--color-border)] p-3 text-sm text-[var(--color-text)]">
                  <input type="checkbox" checked={defaultToolDecisionPruning} onChange={(event) => setDefaultToolDecisionPruning(event.target.checked)} className="mt-0.5 accent-[var(--color-accent)]" />
                  <span><span className="block font-medium">Prune tools by default</span><span className="mt-1 block text-xs text-[var(--color-text-muted)]">Give new chats only tools relevant to each question.</span></span>
                 </label>
                 <label className="flex items-start gap-3 rounded-lg border border-[var(--color-border)] p-3 text-sm text-[var(--color-text)]">
                   <input type="checkbox" checked={defaultSkillDecisionPruning} onChange={(event) => setDefaultSkillDecisionPruning(event.target.checked)} className="mt-0.5 accent-[var(--color-accent)]" />
                   <span><span className="block font-medium">Prune skills by default</span><span className="mt-1 block text-xs text-[var(--color-text-muted)]">Give new chats only skills relevant to each question.</span></span>
                 </label>
                {error && <p className="text-sm text-[var(--color-danger)]">{error}</p>}
                <div className="flex justify-end"><button type="submit" disabled={saving} className="rounded-lg bg-[var(--color-accent)] px-4 py-2 text-sm text-white">{saving ? "Saving..." : "Save changes"}</button></div>
              </form>
            )}
            {state.panel === "documents" && (
              <form
                onSubmit={save}
                className="grid gap-4 rounded-xl border border-[var(--color-border)] bg-[var(--color-surface-elevated)] p-4"
              >
                <label className="grid gap-1.5 text-xs font-semibold text-[var(--color-text-muted)]">
                  Documents uploader URL
                  <input
                    value={documentsUrlUploader}
                    onChange={(event) =>
                      setDocumentsUrlUploader(event.target.value)
                    }
                    type="url"
                    placeholder="Local route (default) or https://..."
                    className="rounded-lg border border-[var(--color-border)] bg-[var(--color-surface)] p-2 text-sm text-[var(--color-text)]"
                  />
                </label>
                <label className="grid gap-1.5 text-xs font-semibold text-[var(--color-text-muted)]">
                  Documents downloader URL
                  <input
                    value={documentsUrlDownloader}
                    onChange={(event) => setDocumentsUrlDownloader(event.target.value)}
                    type="url"
                    placeholder="Local route (default) or https://..."
                    className="rounded-lg border border-[var(--color-border)] bg-[var(--color-surface)] p-2 text-sm text-[var(--color-text)]"
                  />
                </label>
                <p className="text-xs text-[var(--color-text-muted)]">
                  Leave blank to use the lab's local downloader route.
                </p>
                {error && (
                  <p className="text-sm text-[var(--color-danger)]">{error}</p>
                )}
                <div className="flex justify-end">
                  <button
                    type="submit"
                    disabled={saving}
                    className="rounded-lg bg-[var(--color-accent)] px-4 py-2 text-sm text-white"
                  >
                    {saving ? "Saving..." : "Save changes"}
                  </button>
                </div>
              </form>
            )}
            {state.panel === "native-tools" && (
              <NativeToolsPanel api={api} localData={localData} tools={state.nativeTools} onSaveModel={state.updateNativeToolParameter} />
            )}
            {state.panel === "skills" && <SkillsPanel api={api} userId={userId} profileSettingsId={lab.id} />}
            {state.panel === "tools" && (
                <McpSettingsPanel
                  {...state}
                  title={lab.name?.toLowerCase() === "default" ? "Install MCP" : "MCP"}
                  actionLabel={lab.name?.toLowerCase() === "default" ? "Install MCP" : "Add MCP"}
                  removeLabel={lab.name?.toLowerCase() === "default" ? "Delete" : "Remove"}
                onRegister={() => state.setPanel("tools-create")}
              />
            )}
          </div>
        </SettingsNavigation>
      </section>
    </div>
  );
}
