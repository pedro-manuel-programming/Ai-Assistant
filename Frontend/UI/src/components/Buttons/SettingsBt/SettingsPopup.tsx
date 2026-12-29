import { BookOpen, KeyRound, Layers3, Monitor, Sparkles, UserRound } from "lucide-react";
import SettingsPanel from "@/components/Sections/settings_panel/SettingsPanel";
import GlobalUserSettings from "@/components/Sections/settings_panel/global_settings/GlobalUserSettings";
import GlobalUiSettings from "@/components/Sections/settings_panel/global_settings/GlobalUiSettings";
import GlobalProvidersSettings from "@/components/Sections/settings_panel/global_settings/GlobalProvidersSettings";
import LabInstallMcpSetting from "@/components/Sections/settings_panel/settings_sections/LabInstallMcpSetting";
import LabNativeToolsSetting from "@/components/Sections/settings_panel/settings_sections/LabNativeToolsSetting";
import LabSkillsSetting from "@/components/Sections/settings_panel/settings_sections/LabSkillsSetting";
import { useApp } from "@/logic/AppContext";

export default function SettingsPopup() {
  const { authentication, workspace } = useApp();
  const defaultLab = Array.from(workspace.labs.values()).find((lab) => lab.name?.toLowerCase() === "default") || Array.from(workspace.labs.values())[0];
  const labId = defaultLab?.id;
  const unavailable = <p className="rounded-2xl border border-[#e6dfd2] bg-[#fffdf8] p-5 text-sm text-[#83786c]">Create or select a lab to manage these settings.</p>;
  const buttons = [
    { id: "user", label: "User Data", description: authentication.session?.identity?.email || "Account identity", icon: <UserRound className="size-4 shrink-0" /> },
    { id: "ui", label: "UI", description: "Appearance and theme", icon: <Monitor className="size-4 shrink-0" /> },
    { id: "providers", label: "Providers", description: "Model API keys", icon: <KeyRound className="size-4 shrink-0" /> },
    { id: "mcp", label: "Install MCP", description: "MCP servers and tools", icon: <Layers3 className="size-4 shrink-0" /> },
    { id: "native-tools", label: "Native Tools", description: "Built-in tools", icon: <Sparkles className="size-4 shrink-0" /> },
    { id: "skills", label: "Skills", description: "Reusable instructions", icon: <BookOpen className="size-4 shrink-0" /> },
  ];
  return <SettingsPanel title="Settings" description="Configure your experience" buttons={buttons} sections={[
    { id: "user", content: <GlobalUserSettings email={authentication.session?.identity?.email} userId={workspace.userId} onLogout={authentication.logout} /> },
    { id: "ui", content: <GlobalUiSettings /> },
    { id: "providers", content: <GlobalProvidersSettings /> },
    { id: "mcp", content: labId === undefined ? unavailable : <LabInstallMcpSetting labId={labId} /> },
    { id: "native-tools", content: labId === undefined ? unavailable : <LabNativeToolsSetting labId={labId} /> },
    { id: "skills", content: labId === undefined ? unavailable : <LabSkillsSetting labId={labId} /> },
  ]} />;
}
