import { useState } from "react";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { useApp } from "@/logic/AppContext";

export default function LabDocumentsSetting({ labId }: { labId: number }) {
  const { workspace, labSettings } = useApp();
  const lab = workspace.labs.get(labId);
  const [uploader, setUploader] = useState(String(lab?.documentsUrlUploader || ""));
  const [downloader, setDownloader] = useState(String(lab?.documentsUrlDownloader || ""));
  const [status, setStatus] = useState("");
  const [saving, setSaving] = useState(false);

  const save = async () => {
    setSaving(true); setStatus("");
    try {
      await labSettings.update(labId, { documents_url_uploader: uploader.trim() || null, documents_url_downloader: downloader.trim() || null });
      setStatus("Changes saved.");
    } catch { setStatus("Unable to save changes."); } finally { setSaving(false); }
  };

  return <SettingLayout title="Documents" description="Configure upload and download routes for this lab.">
    <label className="block space-y-2 text-sm font-medium text-[#665b50]">Documents uploader URL<Input value={uploader} onChange={(event) => setUploader(event.target.value)} placeholder="https://..." className="h-10 rounded-xl border-[#e6dfd2] bg-[#faf8f4]" /></label>
    <label className="block space-y-2 text-sm font-medium text-[#665b50]">Documents downloader URL<Input value={downloader} onChange={(event) => setDownloader(event.target.value)} placeholder="https://..." className="h-10 rounded-xl border-[#e6dfd2] bg-[#faf8f4]" /></label>
    <p className="text-xs text-[#83786c]">Leave either field blank to use the default local route.</p>
    <SaveButton saving={saving} status={status} onClick={() => void save()} />
  </SettingLayout>;
}

function SettingLayout({ title, description, children }: { title: string; description: string; children: React.ReactNode }) {
  return <><div className="mb-6"><p className="mb-2 text-xs font-semibold uppercase tracking-[0.18em] text-[#6f5fa8]">Lab settings</p><h1 className="text-2xl font-semibold text-[#4b3f72]">{title}</h1><p className="mt-1 text-sm text-[#83786c]">{description}</p></div><section className="space-y-5 rounded-2xl border border-[#e6dfd2] bg-[#fffdf8] p-5 shadow-sm">{children}</section></>;
}

function SaveButton({ saving, status, onClick }: { saving: boolean; status: string; onClick: () => void }) {
  return <div className="flex items-center justify-end gap-3 border-t border-[#e6dfd2] pt-4"><span className="text-xs text-[#83786c]">{status}</span><Button type="button" onClick={onClick} disabled={saving} className="rounded-xl bg-[#4b3f72] text-white hover:bg-[#3f345f]">{saving ? "Saving..." : "Save changes"}</Button></div>;
}
