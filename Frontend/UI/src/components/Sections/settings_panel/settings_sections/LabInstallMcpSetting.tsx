import { Plus } from "lucide-react";
import { useEffect, useState } from "react";
import { Button } from "@/components/ui/button";
import { useApp } from "@/logic/AppContext";
import McpRegistrationDialog from "./McpRegistrationDialog";

type Mcp = { id?: number | string; name?: string; type?: string; arguments?: { url?: string; builder?: string; args?: string } };

export default function LabInstallMcpSetting({ labId, onDialogOpenChange }: { labId: number; onDialogOpenChange?: (open: boolean) => void }) {
  const { labSettings } = useApp();
  const [mcps, setMcps] = useState<Mcp[]>([]);
  const [dialogOpen, setDialogOpen] = useState(false);
  const [error, setError] = useState("");

  const loadMcps = async () => {
    try {
      setMcps(await labSettings.mcps.findAll(labId) as Mcp[]);
      setError("");
    } catch {
      setError("Unable to load MCP servers.");
    }
  };

  useEffect(() => { void loadMcps(); }, [labId]);

  const remove = async (mcp: Mcp) => {
    if (mcp.id === undefined) return;
    try {
      await labSettings.mcps.delete(labId, mcp.id);
      setMcps((current) => current.filter((item) => item.id !== mcp.id));
    } catch {
      setError("Unable to remove MCP server.");
    }
  };

  return <>
    <div className="mb-6">
      <p className="mb-2 text-xs font-semibold uppercase tracking-[0.18em] text-[#6f5fa8]">Lab settings</p>
      <h1 className="text-2xl font-semibold text-[#4b3f72]">Install MCP Servers</h1>
      <p className="mt-1 text-sm text-[#83786c]">Register local and remote MCP servers for this lab.</p>
    </div>
    <section className="space-y-4 rounded-2xl border border-[#e6dfd2] bg-[#fffdf8] p-5 shadow-sm">
      <div className="flex items-center justify-between gap-3">
        <h2 className="font-semibold text-[#4b3f72]">Registered servers</h2>
        <Button type="button" onClick={() => setDialogOpen(true)} className="size-9 rounded-xl bg-[#4b3f72] p-0 text-white hover:bg-[#3f345f]" aria-label="Install MCP server">
          <Plus className="size-4" />
        </Button>
      </div>
      {error && <p className="rounded-xl bg-red-50 p-3 text-sm text-red-700">{error}</p>}
      {mcps.length === 0 ? <p className="text-sm text-[#83786c]">No MCP servers are registered.</p> : mcps.map((mcp) => <div key={mcp.id} className="flex items-center justify-between gap-3 rounded-xl border border-[#e6dfd2] bg-[#faf8f4] p-3"><div><p className="font-medium text-[#29252d]">{mcp.name}</p><p className="mt-1 text-xs uppercase text-[#83786c]">{mcp.type}</p></div><button type="button" className="text-xs text-red-600" onClick={() => void remove(mcp)}>Remove</button></div>)}
    </section>
    <McpRegistrationDialog labId={labId} open={dialogOpen} onOpenChange={(open) => { setDialogOpen(open); onDialogOpenChange?.(open); }} onCreated={(mcp) => setMcps((current) => [...current, mcp as Mcp])} />
  </>;
}
