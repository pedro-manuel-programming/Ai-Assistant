import { Save, SlidersHorizontal } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Input } from "@/components/ui/input";
import { useState } from "react";
import { useApp } from "@/logic/AppContext";
import type { SettingsPanelButton } from "../SettingsPanel";

interface GeneralSectionProps {
  labId: number;
}

export default function LabGeneralSettings({ labId }: GeneralSectionProps) {
  const { workspace, labSettings } = useApp();
  const lab = workspace.labs.get(labId);
  const labName = lab?.name || "default";
  const description = typeof lab?.description === "string" ? lab.description : "Default profile";
  const [name, setName] = useState(labName);
  const [labDescription, setLabDescription] = useState(description);
  const [saving, setSaving] = useState(false);
  const [status, setStatus] = useState("");

  const save = async () => {
    setSaving(true);
    setStatus("");
    try {
      await labSettings.update(labId, { name: name.trim(), description: labDescription.trim() || null });
      setStatus("Changes saved.");
    } catch (cause) {
      setStatus(cause instanceof Error ? cause.message : "Unable to save changes.");
    } finally {
      setSaving(false);
    }
  };
  return (
    <>
      <div className="mb-6">
        <p className="mb-2 text-xs font-semibold uppercase tracking-[0.18em] text-[#6f5fa8]">Lab settings</p>
        <h1 className="text-2xl font-semibold text-[#4b3f72]">General</h1>
        <p className="mt-1 text-sm text-[#83786c]">Configure the current lab profile.</p>
      </div>

      <section className="rounded-2xl border border-[#e6dfd2] bg-[#fffdf8] p-5 shadow-sm">
        <div className="space-y-5">
          <label className="block space-y-2 text-sm font-medium text-[#665b50]">
            Lab name
             <Input value={name} onChange={(event) => setName(event.target.value)} className="h-10 rounded-xl border-[#e6dfd2] bg-[#faf8f4]" />
          </label>

          <label className="block space-y-2 text-sm font-medium text-[#665b50]">
            Description
            <textarea
              value={labDescription}
              onChange={(event) => setLabDescription(event.target.value)}
              rows={4}
              className="flex w-full resize-none rounded-xl border border-[#e6dfd2] bg-[#faf8f4] px-3 py-2 text-sm text-[#29252d] outline-none focus:border-[#b8a9ec] focus:ring-2 focus:ring-[#f2efff]"
            />
          </label>
        </div>

        <div className="mt-6 flex justify-end border-t border-[#e6dfd2] pt-4">
          <Button type="button" onClick={() => void save()} disabled={saving || !name.trim()} className="rounded-xl bg-[#4b3f72] text-white hover:bg-[#3f345f]">
            <Save className="size-4" />
            {saving ? "Saving..." : status || "Save changes"}
          </Button>
        </div>
      </section>
    </>
  );
}

export const settingButton: SettingsPanelButton = {
  id: "lab-general-settings",
  label: "Setting",
  description: "Lab identity",
  icon: <SlidersHorizontal className="size-4 shrink-0" />,
};
