import { Settings } from "lucide-react";
import { Button } from "@/components/ui/button";
import {
  Dialog,
  DialogContent,
  DialogTrigger,
} from "@/components/ui/dialog";
import SettingsPopup from "./SettingsPopup";

interface SettingsBtProps {
  iconOnly?: boolean;
}

export default function SettingsBt({ iconOnly = false }: SettingsBtProps) {
  const buttonClassName = iconOnly
    ? "ml-auto group-data-[collapsible=icon]:ml-0"
    : "w-full min-w-0 max-w-full flex-1 overflow-hidden rounded-xl border border-[#e6dfd2] bg-[#fffdf8]/90 px-3 text-[#665b50] shadow-sm transition-all duration-200 hover:border-[#c7b7ff] hover:bg-[#f2efff] hover:text-[#3f3475] hover:shadow-md active:scale-[0.98] group-data-[collapsible=icon]:size-9 group-data-[collapsible=icon]:px-0";

  return (
    <Dialog>
      <DialogTrigger
        render={
          <Button
            aria-label="Settings"
            size={iconOnly ? "icon-lg" : undefined}
            className={buttonClassName}
          >
            <Settings className={iconOnly ? "" : "hidden group-data-[collapsible=icon]:inline-flex"} />
            {!iconOnly && <span className="group-data-[collapsible=icon]:hidden">Settings</span>}
          </Button>
        }
      />
      <DialogContent aria-label="Settings" className="h-[min(45rem,92dvh)] w-[94vw] max-w-5xl grid-rows-[minmax(0,1fr)] p-0 sm:max-w-5xl">
        <SettingsPopup />
      </DialogContent>
    </Dialog>
  );
}
