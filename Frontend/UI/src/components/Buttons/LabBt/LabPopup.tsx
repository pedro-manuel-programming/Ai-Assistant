import { Plus, Search } from "lucide-react";
import { DialogDescription, DialogHeader, DialogTitle } from "@/components/ui/dialog";
import { Input } from "@/components/ui/input";
import { useState } from "react";
import { Button } from "@/components/ui/button";
import SlLabBt from "./SlLabBt";
import { useApp, type WorkspaceItem } from "@/logic/AppContext";
import CreateLabDialog from "./CreateLabDialog";

interface LabPopupProps {
  onSettingsOpen: (lab: WorkspaceItem) => void;
}

export default function LabPopup({ onSettingsOpen }: LabPopupProps) {
  const { workspace } = useApp();
  const [createOpen, setCreateOpen] = useState(false);
  const [query, setQuery] = useState("");
  const labs = Array.from(workspace.labs.values());
  const visible = labs.filter((lab) =>
    `${lab.name ?? ""} ${lab.description ?? ""}`.toLowerCase().includes(query.trim().toLowerCase()),
  );

  return (
    <>
      <div className="flex shrink-0 flex-wrap items-center justify-between gap-4 border-b border-[#e6dfd2] p-5 pr-12 sm:py-6 sm:pl-7 sm:pr-16">
        <DialogHeader className="gap-1">
          <DialogTitle className="text-xl font-semibold text-[#4b3f72]">Workspace</DialogTitle>
          <DialogDescription className="text-[#83786c]">Choose a lab to switch conversations and tools.</DialogDescription>
        </DialogHeader>
        <Button type="button" onClick={() => setCreateOpen(true)} className="h-10 rounded-xl bg-[#4b3f72] px-4 text-white hover:bg-[#3f345f]">
          <Plus className="size-4" /> New lab
        </Button>
      </div>
      <div className="settings-scroll min-h-0 overflow-y-auto overscroll-contain p-3 sm:p-5">
        {labs.length > 5 && (
          <div className="relative mb-3">
            <Search className="pointer-events-none absolute top-3 left-3 size-4 text-[#83786c]" />
            <Input type="search" aria-label="Search labs" placeholder="Search labs" value={query}
              onChange={(event) => setQuery(event.target.value)} className="h-10 rounded-xl border-[#e6dfd2] pl-9" />
          </div>
        )}
        <div className="grid gap-1.5">
          {visible.map((lab) => (
            <SlLabBt key={lab.id} lab={lab} isCurrent={workspace.current_lab === lab.id}
              onSelect={() => void workspace.setCurrentLab(lab.id)} onSettings={() => onSettingsOpen(lab)} />
          ))}
          {!visible.length && <p className="py-8 text-center text-[#83786c]">
            {labs.length ? "No labs match your search." : "Create your first lab to get started."}
          </p>}
        </div>
      </div>
      <CreateLabDialog open={createOpen} onOpenChange={setCreateOpen} onCreated={(lab) => { void workspace.setCurrentLab(lab.id); }} />
    </>
  );
}
