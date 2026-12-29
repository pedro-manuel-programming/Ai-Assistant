import SettingsPanel from "@/components/Sections/settings_panel/SettingsPanel";
import LabGeneralSettings, { settingButton } from "@/components/Sections/settings_panel/settings_sections/LabGeneralSettings";
import LabDocumentsSetting from "@/components/Sections/settings_panel/settings_sections/LabDocumentsSetting";
import LabOptimizationsSetting from "@/components/Sections/settings_panel/settings_sections/LabOptimizationsSetting";
import LabInstallMcpSetting from "@/components/Sections/settings_panel/settings_sections/LabInstallMcpSetting";
import LabNativeToolsSetting from "@/components/Sections/settings_panel/settings_sections/LabNativeToolsSetting";
import LabSkillsSetting from "@/components/Sections/settings_panel/settings_sections/LabSkillsSetting";
import LabSystemPromptsSetting from "@/components/Sections/settings_panel/settings_sections/LabSystemPromptsSetting";
import LabPathsSetting from "@/components/Sections/settings_panel/settings_sections/LabPathsSetting";
import { BookOpen, FileText, FolderOpen, Layers3, MessageSquareText, Sparkles, Wrench } from "lucide-react";
import { useApp } from "@/logic/AppContext";

interface LabSettingsPopupProps {
  labId: number;
  onInstallDialogChange?: (open: boolean) => void;
}

export default function LabSettingsPopup({ labId, onInstallDialogChange }: LabSettingsPopupProps) {
  const { workspace } = useApp();
  const labName = workspace.labs.get(labId)?.name || "default";
  const buttons = [
    settingButton,
    { id: "documents", label: "Documents", description: "Document routes", icon: <FileText className="size-4 shrink-0" /> },
    { id: "optimizations", label: "Optimizations", description: "Context and tools", icon: <Sparkles className="size-4 shrink-0" /> },
    { id: "mcp", label: labName.toLowerCase() === "default" ? "Install MCP" : "MCP", description: "MCP servers and tools", icon: <Layers3 className="size-4 shrink-0" /> },
     { id: "native-tools", label: "Native Tools", description: "Built-in tools", icon: <Wrench className="size-4 shrink-0" /> },
     { id: "paths", label: "Paths", description: "Searchable directories", icon: <FolderOpen className="size-4 shrink-0" /> },
    { id: "skills", label: "Skills", description: "Reusable instructions", icon: <BookOpen className="size-4 shrink-0" /> },
    { id: "system-prompts", label: "System Prompts", description: "Chat instructions", icon: <MessageSquareText className="size-4 shrink-0" /> },
  ];

  return (
    <SettingsPanel
      title={labName}
      description="Configure this lab"
      buttons={buttons}
      sections={[
        {
          id: settingButton.id,
          content: <LabGeneralSettings labId={labId} />,
        },
        { id: "documents", content: <LabDocumentsSetting labId={labId} /> },
        { id: "optimizations", content: <LabOptimizationsSetting labId={labId} /> },
        { id: "mcp", content: <LabInstallMcpSetting labId={labId} onDialogOpenChange={onInstallDialogChange} /> },
        { id: "native-tools", content: <LabNativeToolsSetting labId={labId} /> },
        { id: "paths", content: <LabPathsSetting labId={labId} /> },
        { id: "skills", content: <LabSkillsSetting labId={labId} /> },
        { id: "system-prompts", content: <LabSystemPromptsSetting labId={labId} /> },
      ]}
    />
  );
}
