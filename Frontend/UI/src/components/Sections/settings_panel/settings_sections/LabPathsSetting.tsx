import { useEffect, useRef, useState, type ChangeEvent, type FormEvent } from "react";
import { FolderOpen, Pencil, Plus, Trash2 } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { Dialog, DialogContent, DialogDescription, DialogHeader, DialogTitle } from "@/components/ui/dialog";
import { useApp } from "@/logic/AppContext";

type LabPath = { id?: number | string; path: string; permission: "ALLOWED" | "BLOCKED"; allowSubfolders: boolean };
type DirectoryPickerWindow = Window & { showDirectoryPicker?: () => Promise<{ name: string }> };
const emptyPath: LabPath = { path: "", permission: "ALLOWED", allowSubfolders: true };

function PathDialog({ labId, path, open, onOpenChange, onSaved }: { labId: number; path: LabPath | null; open: boolean; onOpenChange: (open: boolean) => void; onSaved: (path: LabPath) => void | Promise<void> }) {
  const { labSettings } = useApp();
  const [form, setForm] = useState<LabPath>(emptyPath);
  const [error, setError] = useState("");
  const [saving, setSaving] = useState(false);
  const directoryInput = useRef<HTMLInputElement>(null);

  useEffect(() => {
    setForm(path ? { path: path.path, permission: path.permission, allowSubfolders: path.allowSubfolders } : emptyPath);
    setError("");
  }, [path, open]);

  const submit = async (event: FormEvent) => {
    event.preventDefault();
    setSaving(true);
    setError("");
    try {
      const response = path?.id === undefined
        ? await labSettings.paths.create(labId, form)
        : await labSettings.paths.update(labId, path.id, form);
      const saved = {
        ...form,
        ...(response as Partial<LabPath>),
        id: path?.id ?? (response as Partial<LabPath>).id,
      };
      await onSaved(saved);
      onOpenChange(false);
    } catch (caught) {
      setError(caught instanceof Error && caught.message ? caught.message : "Unable to save lab path.");
    } finally {
      setSaving(false);
    }
  };

  const chooseDirectory = async () => {
    const picker = (window as DirectoryPickerWindow).showDirectoryPicker;
    if (picker) {
      try {
        const directory = await picker();
        setForm((current) => ({ ...current, path: `/workspace/${directory.name}` }));
      } catch {
        // Closing the native picker is not an error.
      }
      return;
    }
    directoryInput.current?.click();
  };

  const selectedDirectory = (event: ChangeEvent<HTMLInputElement>) => {
    const relativePath = event.target.files?.[0]?.webkitRelativePath;
    const directory = relativePath?.split("/")[0];
    if (directory) setForm((current) => ({ ...current, path: `/workspace/${directory}` }));
    event.target.value = "";
  };

  return <Dialog open={open} onOpenChange={onOpenChange}>
    <DialogContent className="w-[94vw] max-w-[42rem] border-[#e6dfd2] bg-[#fffdf8] shadow-2xl shadow-[#51483c]/15">
      <DialogHeader><DialogTitle>{path ? "Edit lab path" : "Add lab path"}</DialogTitle><DialogDescription>Register a directory that the lab may search with native tools.</DialogDescription></DialogHeader>
      <form onSubmit={(event) => void submit(event)} className="space-y-4">
        {error && <p role="alert" className="rounded-xl bg-red-50 p-3 text-sm text-red-700">{error}</p>}
        <label className="grid gap-2 text-sm font-medium text-[#665b50]">Directory path<div className="flex gap-2"><Input required value={form.path} onChange={(event) => setForm({ ...form, path: event.target.value })} placeholder="/workspace/projects" className="rounded-xl border-[#e6dfd2] bg-[#faf8f4]" /><Button type="button" onClick={() => void chooseDirectory()} variant="outline" className="shrink-0 rounded-xl border-[#d8cde9] text-[#4b3f72]">Choose folder</Button></div></label>
        <input ref={directoryInput} type="file" {...({ webkitdirectory: "", directory: "" } as Record<string, string>)} className="hidden" onChange={selectedDirectory} />
        <label className="grid gap-2 text-sm font-medium text-[#665b50]">Permission<select value={form.permission} onChange={(event) => setForm({ ...form, permission: event.target.value as LabPath["permission"] })} className="h-10 rounded-xl border border-[#e6dfd2] bg-[#faf8f4] px-3 text-sm outline-none focus:border-[#b8a9ec]"><option value="BLOCKED">Blocked, ask before searching</option><option value="ALLOWED">Allowed without asking</option></select></label>
        <label className="flex cursor-pointer items-start gap-3 rounded-xl border border-[#e6dfd2] bg-[#faf8f4] p-3 text-sm text-[#665b50]"><input type="checkbox" checked={form.allowSubfolders} onChange={(event) => setForm({ ...form, allowSubfolders: event.target.checked })} className="mt-0.5 size-4 accent-[#4b3f72]" /><span><span className="font-medium text-[#29252d]">Allow subfolders</span><span className="mt-1 block text-xs leading-5 text-[#83786c]">Allow native tools to search recursively below this directory.</span></span></label>
        <p className="text-xs leading-5 text-[#83786c]">The picker maps the selected folder to `/workspace/&lt;folder&gt;`. Edit the path for a custom Docker mount. The directory must be mounted into the backend container.</p>
        <div className="flex justify-end border-t border-[#e6dfd2] pt-4"><Button type="submit" disabled={saving} className="rounded-xl bg-[#4b3f72] text-white hover:bg-[#3f345f]">{saving ? "Saving..." : path ? "Save path" : "Add path"}</Button></div>
      </form>
    </DialogContent>
  </Dialog>;
}

export default function LabPathsSetting({ labId }: { labId: number }) {
  const { labSettings } = useApp();
  const [paths, setPaths] = useState<LabPath[]>([]);
  const [editing, setEditing] = useState<LabPath | null>(null);
  const [dialogOpen, setDialogOpen] = useState(false);
  const [error, setError] = useState("");

  const reload = async () => {
    try {
      const items = await labSettings.paths.findAll(labId);
      setPaths(items.map((item) => ({
        id: String(item.id),
        path: String(item.path || ""),
        permission: String(item.permission || "").toUpperCase() === "ALLOWED" ? "ALLOWED" : "BLOCKED",
        allowSubfolders: item.allowSubfolders !== false,
      })));
      setError("");
    } catch {
      setError("Unable to load lab paths.");
    }
  };

  useEffect(() => {
    void reload();
  }, [labId]);

  const remove = async (path: LabPath) => {
    if (path.id === undefined || !window.confirm(`Remove ${path.path} from this lab?`)) return;
    try {
      await labSettings.paths.delete(labId, path.id);
      await reload();
    } catch {
      setError("Unable to remove lab path.");
    }
  };

  return <>
    <div className="mb-6"><p className="mb-2 text-xs font-semibold uppercase tracking-[0.18em] text-[#6f5fa8]">Lab settings</p><h1 className="text-2xl font-semibold text-[#4b3f72]">Paths</h1><p className="mt-1 text-sm text-[#83786c]">Control which mounted directories native tools can search.</p></div>
    {error && <p role="alert" className="mb-4 text-sm text-red-600">{error}</p>}
    <section className="space-y-4 rounded-2xl border border-[#e6dfd2] bg-[#fffdf8] p-5 shadow-sm">
      <div className="flex items-center justify-between gap-3"><h2 className="flex items-center gap-2 font-semibold text-[#4b3f72]"><FolderOpen className="size-4" />Searchable directories</h2><Button type="button" onClick={() => { setEditing(null); setDialogOpen(true); }} className="size-9 rounded-xl bg-[#4b3f72] p-0 text-white hover:bg-[#3f345f]" aria-label="Add lab path"><Plus className="size-4" /></Button></div>
      {paths.length === 0 && <p className="rounded-xl bg-[#faf8f4] p-4 text-sm text-[#83786c]">No paths registered. Add a directory mounted into the backend.</p>}
      {paths.map((path) => <div key={path.id} className="flex items-start justify-between gap-3 rounded-xl border border-[#e6dfd2] bg-[#faf8f4] p-3"><div className="min-w-0"><p className="break-all font-medium text-[#29252d]">{path.path}</p><div className="mt-2 flex flex-wrap gap-2"><span className={`inline-flex rounded-full px-2 py-1 text-[11px] font-semibold uppercase tracking-wide ${path.permission === "ALLOWED" ? "bg-emerald-100 text-emerald-800" : "bg-amber-100 text-amber-800"}`}>{path.permission === "ALLOWED" ? "Allowed" : "Blocked"}</span><span className="inline-flex rounded-full bg-[#ebe7f5] px-2 py-1 text-[11px] font-semibold uppercase tracking-wide text-[#5d4d83]">{path.allowSubfolders ? "Includes subfolders" : "Folder only"}</span></div></div><div className="flex shrink-0 gap-1"><button type="button" aria-label={`Edit ${path.path}`} className="rounded-lg p-2 text-[#6f5fa8] hover:bg-[#f2efff]" onClick={() => { setEditing(path); setDialogOpen(true); }}><Pencil className="size-4" /></button><button type="button" aria-label={`Delete ${path.path}`} className="rounded-lg p-2 text-[#a35455] hover:bg-red-50" onClick={() => void remove(path)}><Trash2 className="size-4" /></button></div></div>)}
    </section>
    <PathDialog
      labId={labId}
      path={editing}
      open={dialogOpen}
      onOpenChange={setDialogOpen}
      onSaved={async (saved) => {
        setPaths((current) => saved.id === undefined
          ? [...current, saved]
          : current.map((item) => String(item.id) === String(saved.id) ? saved : item));
        await reload();
      }}
    />
  </>;
}
