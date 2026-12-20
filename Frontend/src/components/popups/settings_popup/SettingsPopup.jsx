import {
  LuLayers3,
  LuMonitor,
  LuSparkles,
  LuSettings,
  LuUserRound,
  LuX,
  LuBookOpen,
} from "react-icons/lu";
import UserSettingsPanel from "./settings/user_settings_panel/UserSettingsPanel.jsx";
import UiSettingsPanel from "./settings/ui_settings_panel/UiSettingsPanel.jsx";
import McpSettingsPanel from "./settings/mcp_settings_panel/McpSettingsPanel.jsx";
import McpRegistrationPanel from "./settings/mcp_registration_panel/McpRegistrationPanel.jsx";
import SettingsBreadcrumb from "./settings/settings_breadcrumb/SettingsBreadcrumb.jsx";
import SettingsHomePanel from "./settings/settings_home_panel/SettingsHomePanel.jsx";
import useSettingsLogic from "./settings/use_settings_logic/useSettingsLogic.js";
import SettingsNavigation from "./settings/settings_navigation/SettingsNavigation.jsx";
import NativeToolsPanel from "./settings/native_tools_panel/NativeToolsPanel.jsx";
import SkillsPanel from "./settings/skills_panel/SkillsPanel.jsx";

export default function SettingsPopup({
  api,
  email,
  userId,
  userData,
  localData,
  theme,
  onThemeChange,
  onClose,
  initialPanel = "user",
  profileSettingsId,
}) {
  const state = useSettingsLogic({
    api,
    email,
    userId,
    userData,
    onClose,
    initialPanel,
    profileSettingsId,
  });
  const navigation = [
    ["user", "User Data", email, LuUserRound],
    ["ui", "UI", "Appearance and theme", LuMonitor],
    ["tools", "Install MCP", "Install and manage MCP servers and tools", LuLayers3],
    ["native-tools", "Native-Tools", "Built-in tools available everywhere", LuSparkles],
    ["skills", "Skills", "Reusable model instructions", LuBookOpen],
  ];

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center bg-[var(--color-overlay)] p-4"
      onMouseDown={(event) => event.target === event.currentTarget && onClose()}
    >
      <section
        className="wave-popup relative grid h-[min(720px,calc(100vh-2rem))] w-full max-w-5xl overflow-hidden rounded-2xl border border-[var(--color-border)] bg-[var(--color-surface)] shadow-2xl md:grid-cols-[250px_minmax(0,1fr)]"
        onMouseDown={(event) => event.stopPropagation()}
      >
        <header className="absolute right-5 top-5 z-10">
          <button
            type="button"
            onClick={onClose}
            aria-label="Close settings"
            className="grid h-8 w-8 place-items-center rounded-lg text-[var(--color-text-muted)] hover:bg-[var(--color-surface-hover)]"
          >
            <LuX className="h-4 w-4" />
          </button>
        </header>
        <SettingsNavigation
          title="Settings"
          subtitle="Configure your experience"
          activePath={state.panel}
          items={navigation.map(([value, label, description, Icon]) => ({
            value,
            label,
            description,
            Icon,
          }))}
          onNavigate={state.setPanel}
        >
          {state.panel && (
            <SettingsBreadcrumb
              panel={state.panel}
              selectedMcp={state.mcps.find(
                (mcp) => mcp.id === state.selectedMcpId,
              )}
              onHome={() => state.setPanel(null)}
              onMcp={() => {
                state.setSelectedMcpId(null);
                state.setTools([]);
              }}
            />
          )}
          {!state.panel && (
            <SettingsHomePanel email={email} onSelect={state.setPanel} toolsLabel="Install MCP" />
          )}
          {state.panel === "user" && (
            <UserSettingsPanel email={email} userId={userId} />
          )}
          {state.panel === "ui" && (
            <UiSettingsPanel theme={theme} onThemeChange={onThemeChange} />
          )}
          {state.panel === "tools" && (
            <McpSettingsPanel
              {...state}
              title="Install MCP"
              actionLabel="Install MCP"
              removeLabel="Delete"
              onRegister={() => state.setPanel("tools-create")}
            />
          )}
          {state.panel === "tools-create" && (
            <McpRegistrationPanel
              values={state.formValues}
              setters={state.formSetters}
              onSubmit={state.registerMcp}
              onCancel={() => state.setPanel("tools")}
            />
          )}
          {state.panel === "native-tools" && (
            <NativeToolsPanel api={api} localData={localData} tools={state.nativeTools} onSaveModel={state.updateNativeToolParameter} />
          )}
          {state.panel === "skills" && <SkillsPanel api={api} userId={userId} profileSettingsId={profileSettingsId || userData.getDefaultLabId()} />}
        </SettingsNavigation>
      </section>
    </div>
  );
}
