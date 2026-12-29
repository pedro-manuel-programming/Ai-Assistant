import { useState, type ChangeEvent, type Dispatch, type FormEvent, type ReactNode, type SetStateAction } from "react";
import { Button } from "@/components/ui/button";
import { Dialog, DialogContent, DialogDescription, DialogHeader, DialogTitle } from "@/components/ui/dialog";
import { Input } from "@/components/ui/input";
import { useApp } from "@/logic/AppContext";

type McpType = "local" | "remote";
const initialForm = { name: "", type: "local" as McpType, builder: "npx", args: "", envText: "", url: "", transport: "AUTO", auth: "NONE", token: "", header: "X-API-Key", value: "" };
interface Props { labId: number; open: boolean; onOpenChange: (open: boolean) => void; onCreated: (mcp: Record<string, unknown>) => void }

export default function McpRegistrationDialog({ labId, open, onOpenChange, onCreated }: Props) {
  const { labSettings } = useApp();
  const [form, setForm] = useState(initialForm);
  const [showAdvanced, setShowAdvanced] = useState(false);
  const [error, setError] = useState("");
  const [saving, setSaving] = useState(false);
  const update = (key: keyof typeof initialForm) => (event: ChangeEvent<HTMLInputElement | HTMLSelectElement>) => setForm((current) => ({ ...current, [key]: event.target.value }));
  const parseEnvironment = () => Object.fromEntries(form.envText.split("\n").map((line) => line.trim()).filter(Boolean).map((line) => { const separator = line.indexOf("="); if (separator <= 0) throw new Error(`Invalid environment variable: ${line}`); return [line.slice(0, separator).trim(), line.slice(separator + 1)]; }));
  const createPayload = () => {
    const headers = form.auth === "BEARER" ? { Authorization: `Bearer ${form.token}` } : form.auth === "API_KEY" ? { [form.header]: form.value } : {};
    const args = form.type === "local" ? { builder: form.builder, args: form.args, env: parseEnvironment() } : { url: form.url, transport: form.transport, headers };
    return { name: form.name.trim(), type: form.type, arguments: args, loadPolicy: "LAZY", enabled: true, restartOnFailure: false, environment: form.type === "local" ? "LOCAL" : "RESTRICTED" };
  };
  const submit = async (event: FormEvent) => {
    event.preventDefault(); setSaving(true); setError("");
    try { const payload = createPayload(); await labSettings.mcps.validate(labId, payload); const created = await labSettings.mcps.create(labId, payload); onCreated(created); setForm(initialForm); setShowAdvanced(false); onOpenChange(false); }
    catch (cause) { setError(cause instanceof Error ? cause.message : "Unable to add MCP server."); }
    finally { setSaving(false); }
  };
  return <Dialog open={open} onOpenChange={onOpenChange}>
    <DialogContent className="max-h-[90vh] w-[94vw] max-w-[42rem] overflow-y-auto border-[#e6dfd2] bg-[#fffdf8] shadow-2xl shadow-[#51483c]/15 sm:max-w-[42rem]">
      <DialogHeader><DialogTitle>Install MCP server</DialogTitle><DialogDescription>Configure a local or remote MCP server for this lab.</DialogDescription></DialogHeader>
      <form onSubmit={(event) => void submit(event)} className="space-y-4">
        {error && <p className="rounded-xl bg-red-50 p-3 text-sm text-red-700">{error}</p>}
        <Field label="Server name"><Input required value={form.name} onChange={update("name")} placeholder="My MCP server" className="rounded-xl border-[#e6dfd2] bg-[#faf8f4]" /></Field>
        <Field label="Server type"><select value={form.type} onChange={update("type")} className="h-10 rounded-xl border border-[#e6dfd2] bg-[#faf8f4] px-3 text-sm"><option value="local">Local server</option><option value="remote">Remote server</option></select></Field>
        {form.type === "local" ? <LocalFields form={form} update={update} setForm={setForm} /> : <RemoteFields form={form} update={update} showAdvanced={showAdvanced} setShowAdvanced={setShowAdvanced} />}
        <div className="flex justify-end border-t border-[#e6dfd2] pt-4"><Button type="submit" disabled={saving} className="rounded-xl bg-[#4b3f72] text-white hover:bg-[#3f345f]">{saving ? "Installing..." : "Install MCP"}</Button></div>
      </form>
    </DialogContent>
  </Dialog>;
}

function LocalFields({ form, update, setForm }: { form: typeof initialForm; update: (key: keyof typeof initialForm) => (event: ChangeEvent<HTMLInputElement | HTMLSelectElement>) => void; setForm: Dispatch<SetStateAction<typeof initialForm>> }) {
  return <><Field label="Builder"><Input value={form.builder} onChange={update("builder")} placeholder="npx" className="rounded-xl border-[#e6dfd2] bg-[#faf8f4]" /></Field><Field label="Arguments"><Input value={form.args} onChange={update("args")} placeholder="-y @modelcontextprotocol/server-filesystem /tmp" className="rounded-xl border-[#e6dfd2] bg-[#faf8f4]" /></Field><Field label="Environment variables"><textarea value={form.envText} onChange={(event) => setForm((current) => ({ ...current, envText: event.target.value }))} placeholder="KEY=value" rows={4} className="w-full rounded-xl border border-[#e6dfd2] bg-[#faf8f4] px-3 py-2 text-sm outline-none focus:border-[#b8a9ec]" /></Field></>;
}

function RemoteFields({ form, update, showAdvanced, setShowAdvanced }: { form: typeof initialForm; update: (key: keyof typeof initialForm) => (event: ChangeEvent<HTMLInputElement | HTMLSelectElement>) => void; showAdvanced: boolean; setShowAdvanced: (value: boolean) => void }) {
  return <><Field label="Server URL"><Input required type="url" value={form.url} onChange={update("url")} placeholder="https://example.com/mcp" className="rounded-xl border-[#e6dfd2] bg-[#faf8f4]" /></Field><Field label="Transport"><select value={form.transport} onChange={update("transport")} className="h-10 rounded-xl border border-[#e6dfd2] bg-[#faf8f4] px-3 text-sm"><option value="AUTO">Auto</option><option value="SSE">SSE</option><option value="STREAMABLE_HTTP">Streamable HTTP</option></select></Field><button type="button" onClick={() => setShowAdvanced(!showAdvanced)} className="text-left text-sm font-medium text-[#6f5fa8]">{showAdvanced ? "Hide advanced authentication" : "Show advanced authentication"}</button>{showAdvanced && <AuthFields form={form} update={update} />}</>;
}

function AuthFields({ form, update }: { form: typeof initialForm; update: (key: keyof typeof initialForm) => (event: ChangeEvent<HTMLInputElement | HTMLSelectElement>) => void }) {
  return <div className="grid gap-3 rounded-xl border border-[#e6dfd2] bg-[#faf8f4] p-3"><Field label="Authentication"><select value={form.auth} onChange={update("auth")} className="h-10 rounded-xl border border-[#e6dfd2] bg-[#fffdf8] px-3 text-sm"><option value="NONE">None</option><option value="BEARER">Bearer token</option><option value="API_KEY">API key</option></select></Field>{form.auth === "BEARER" && <Field label="Bearer token"><Input type="password" value={form.token} onChange={update("token")} className="rounded-xl border-[#e6dfd2] bg-[#fffdf8]" /></Field>}{form.auth === "API_KEY" && <><Field label="Header name"><Input value={form.header} onChange={update("header")} className="rounded-xl border-[#e6dfd2] bg-[#fffdf8]" /></Field><Field label="API key"><Input type="password" value={form.value} onChange={update("value")} className="rounded-xl border-[#e6dfd2] bg-[#fffdf8]" /></Field></>}</div>;
}

function Field({ label, children }: { label: string; children: ReactNode }) { return <label className="grid gap-2 text-sm font-medium text-[#665b50]">{label}{children}</label>; }
