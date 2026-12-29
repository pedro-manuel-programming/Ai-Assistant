import { useEffect, useState } from "react";
import { AppWindow, ArrowUpRight, Calculator, Globe2, Image as ImageIcon, ListTree } from "lucide-react";
import { useApp } from "@/logic/AppContext";
import ImageModelPicker from "@/components/Buttons/ImageModelPicker/ImageModelPicker";
import { Dialog, DialogContent, DialogDescription, DialogHeader, DialogTitle } from "@/components/ui/dialog";

interface Tool { id?: number | string; name?: string; description?: string; parameters?: Array<{ id?: number | string; name?: string; value?: unknown }> }

const toolGroups = [
  { name: "Image Generation", icon: ImageIcon, tint: "bg-[#f4e8ff] text-[#8052a8]", tools: ["native_generate_image", "native_list_image_models"] },
  { name: "Math", icon: Calculator, tint: "bg-[#e5f5f0] text-[#287867]", tools: ["native_render_math"] },
  { name: "MCP Apps", icon: AppWindow, tint: "bg-[#fff0d8] text-[#a36a1c]", tools: ["native_read_mcp_app"] },
  { name: "Web", icon: Globe2, tint: "bg-[#e7efff] text-[#4b67a8]", tools: ["native_search_web", "native_search_images", "native_search_videos", "native_web_fetch", "native_web_fetch_url"] },
  { name: "Tool Discovery", icon: ListTree, tint: "bg-[#ffe8e7] text-[#a35455]", tools: ["native_list_tools", "native_load_tools", "native_load_tool", "native_get_tool_result"] },
];

export default function LabNativeToolsSetting({ labId }: { labId: number }) {
  const { labSettings } = useApp();
  const [tools, setTools] = useState<Tool[]>([]);
  const [error, setError] = useState("");
  const [selectedGroupName, setSelectedGroupName] = useState<string | null>(null);

  useEffect(() => {
    void labSettings.nativeTools(labId)
      .then((items) => setTools(items as Tool[]))
      .catch(() => setError("Unable to load native tools."));
  }, [labId]);

  const modelParameter = (tool: Tool) => tool.parameters?.find((parameter) => parameter.name === "model");
  const update = async (tool: Tool, parameter: NonNullable<Tool["parameters"]>[number], value: string) => {
    if (tool.id === undefined || parameter.id === undefined) return;
    try {
      await labSettings.updateNativeToolParameter(labId, tool.id, parameter.id, value);
      setTools((current) => current.map((item) => item.id === tool.id
        ? { ...item, parameters: item.parameters?.map((entry) => entry.id === parameter.id ? { ...entry, value } : entry) }
        : item));
    } catch {
      setError("Unable to save the tool parameter.");
    }
  };

  const knownTools = new Set(toolGroups.flatMap((group) => group.tools));
  const groups = [
    ...toolGroups.map((group) => ({ ...group, items: tools.filter((tool) => group.tools.includes(tool.name || "")) })),
    { name: "Other", icon: ListTree, tint: "bg-[#eee9e2] text-[#776d62]", tools: [], items: tools.filter((tool) => !knownTools.has(tool.name || "")) },
  ].filter((group) => group.items.length > 0);
  const selectedGroup = groups.find((group) => group.name === selectedGroupName);

  return <>
    <div className="mb-6">
      <p className="mb-2 text-xs font-semibold uppercase tracking-[0.18em] text-[#6f5fa8]">Lab settings</p>
      <h1 className="text-2xl font-semibold text-[#4b3f72]">Native Tools</h1>
      <p className="mt-1 text-sm text-[#83786c]">Configure built-in tools available to this lab.</p>
    </div>
    {error && <p role="alert" className="mb-4 text-sm text-red-600">{error}</p>}
    <div className="space-y-5">
      <div className="grid gap-4 md:grid-cols-2 lg:grid-cols-3">
        {groups.map((group) => <button key={group.name} type="button" onClick={() => setSelectedGroupName(group.name)} className="group relative isolate min-h-44 overflow-hidden rounded-3xl border border-[#e6dfd2] bg-[#fffdf8] p-5 text-left shadow-[0_10px_30px_-18px_rgba(81,72,60,0.45)] transition-all duration-300 hover:-translate-y-1 hover:border-[#c7b7ff] hover:shadow-[0_18px_35px_-18px_rgba(81,72,60,0.5)]">
          <span className="pointer-events-none absolute -right-10 -bottom-12 size-36 rounded-full bg-[#f2efff] opacity-70 transition-transform duration-500 group-hover:scale-150" />
          <div className="relative flex h-full flex-col justify-between gap-8">
            <span className={`grid size-11 place-items-center rounded-2xl ${group.tint} shadow-sm transition-transform duration-300 group-hover:rotate-3 group-hover:scale-105`}><group.icon className="size-5" strokeWidth={1.8} /></span>
            <div><div className="flex items-end justify-between gap-3"><h3 className="font-semibold tracking-tight text-[#29252d]">{group.name}</h3><ArrowUpRight className="size-4 text-[#a89c90] transition-transform duration-300 group-hover:-translate-y-0.5 group-hover:translate-x-0.5 group-hover:text-[#83786c]" /></div><p className="mt-1 text-xs text-[#83786c]">{group.items.length} configured tool{group.items.length === 1 ? "" : "s"}</p></div>
          </div>
        </button>)}
      </div>
      {tools.length === 0 && !error && <p className="rounded-2xl border border-[#e6dfd2] p-5 text-sm text-[#83786c]">No native tools are available.</p>}
    </div>
    <Dialog open={selectedGroup !== undefined} onOpenChange={(open) => { if (!open) setSelectedGroupName(null); }}>
      <DialogContent className="w-[min(94vw,42rem)] border-[#e6dfd2] bg-[#fffdf8] shadow-2xl shadow-[#51483c]/15">
        <DialogHeader>
          <DialogTitle>{selectedGroup?.name}</DialogTitle>
          <DialogDescription>Native tools in this group.</DialogDescription>
        </DialogHeader>
        <div className="max-h-[min(28rem,55dvh)] space-y-3 overflow-y-auto">
          {selectedGroup?.items.map((tool) => {
            const parameter = modelParameter(tool);
            return <div key={tool.id || tool.name} className="rounded-xl border border-[#e6dfd2] bg-[#faf8f4] p-4"><h3 className="font-medium text-[#29252d]">{tool.name}</h3><p className="mt-1 text-sm text-[#83786c]">{tool.description || "Built-in lab tool."}</p>{parameter && <div className="mt-4 border-t border-[#e6dfd2] pt-4"><p className="mb-2 text-sm font-medium text-[#665b50]">Default image model</p><ImageModelPicker value={String(parameter.value ?? "")} onChange={(value) => void update(tool, parameter, value)} /><p className="mt-2 text-xs text-[#83786c]">Used when this tool receives <code className="text-[#6f5fa8]">model: default</code>.</p></div>}</div>;
          })}
        </div>
      </DialogContent>
    </Dialog>
  </>;
}
