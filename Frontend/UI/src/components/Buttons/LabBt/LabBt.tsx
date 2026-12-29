import { Button } from "@/components/ui/button";
import { useState } from "react";
import { FlaskConical } from "lucide-react";
import {
  Dialog,
  DialogContent,
  DialogTrigger,
} from "@/components/ui/dialog";
import type { WorkspaceItem } from "@/logic/AppContext";
import LabPopup from "./LabPopup";
import LabSettingsPopup from "./LabSettingsPopup";

export default function LabBt() {
  const [workspaceOpen, setWorkspaceOpen] = useState(false);
  const [settingsLab, setSettingsLab] = useState<WorkspaceItem | null>(null);
  const [installDialogOpen, setInstallDialogOpen] = useState(false);

  const openLabSettings = (lab: WorkspaceItem) => {
    setWorkspaceOpen(false);
    setSettingsLab(lab);
  };

  return (
    <>
      <Dialog open={workspaceOpen} onOpenChange={setWorkspaceOpen}>
      <DialogTrigger
        render={
          <Button
            aria-label="Labs"
            className="w-full min-w-0 max-w-full flex-1 overflow-hidden rounded-xl border border-[#e6dfd2] bg-[#fffdf8]/90 px-3 text-[#665b50] shadow-sm transition-all duration-200 hover:border-[#c7b7ff] hover:bg-[#f2efff] hover:text-[#3f3475] hover:shadow-md active:scale-[0.98] group-data-[collapsible=icon]:size-9 group-data-[collapsible=icon]:px-0"
          >
            <FlaskConical className="hidden group-data-[collapsible=icon]:inline-flex" />
            <span className="group-data-[collapsible=icon]:hidden">Labs</span>
          </Button>
        }
      />
      <DialogContent className="flex! max-h-[88dvh] w-[94vw] max-w-3xl flex-col gap-0 overflow-hidden rounded-2xl border-[#e6dfd2] bg-[#fffdf8] p-0 shadow-2xl shadow-[#51483c]/15 sm:max-w-3xl">
        <LabPopup onSettingsOpen={openLabSettings} />
      </DialogContent>
      </Dialog>
      <Dialog
          open={settingsLab !== null}
          onOpenChange={(open) => {
            if (!open) {
              setInstallDialogOpen(false);
              setSettingsLab(null);
            }
        }}
      >
        <DialogContent aria-label="Lab settings" className={`h-[min(45rem,92dvh)] w-[94vw] max-w-5xl grid-rows-[minmax(0,1fr)] p-0 transition-[filter] duration-150 sm:max-w-5xl ${installDialogOpen ? "blur-sm" : ""}`}>
          {settingsLab && <LabSettingsPopup labId={settingsLab.id} onInstallDialogChange={setInstallDialogOpen} />}
        </DialogContent>
      </Dialog>
    </>
  );
}
