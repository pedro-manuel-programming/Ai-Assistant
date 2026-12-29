import { useState } from "react";
import { Button } from "@/components/ui/button";
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogHeader,
  DialogTitle,
  DialogTrigger,
} from "@/components/ui/dialog";
import { useApp } from "@/logic/AppContext";
import ModelPickerPopup from "./ModelPickerPopup";
import ProviderIcon from "@/components/ProviderIcon/ProviderIcon";

const displayModelName = (model: string) => model.includes("/") ? model.slice(model.indexOf("/") + 1) : model;

export default function ModelPickerBt() {
  const { currentModel, currentModelPath } = useApp();
  const [open, setOpen] = useState(false);

  return (
    <Dialog open={open} onOpenChange={setOpen}>
      <DialogTrigger
        render={
          <Button
            type="button"
            variant="ghost"
            aria-label="Choose model"
            className="h-9 max-w-48 gap-2 rounded-xl px-3 text-[#665b50] hover:bg-[#f2efff] hover:text-[#4b3f72]"
          >
            <ProviderIcon provider={currentModel} broker={currentModelPath} size="sm" />
            <span className="max-w-32 truncate text-xs">{currentModel ? displayModelName(currentModel) : "Choose model"}</span>
          </Button>
        }
      />
      <DialogContent className="max-h-[90vh] w-[94vw] max-w-[64rem] min-w-0 overflow-y-auto border-[#e6dfd2] bg-[#fffdf8] shadow-2xl shadow-[#51483c]/15 sm:max-w-[64rem]">
        <DialogHeader>
          <DialogTitle>Model Picker</DialogTitle>
          <DialogDescription>{currentModel || "Choose a model for this conversation."}</DialogDescription>
        </DialogHeader>
        <ModelPickerPopup open={open} onSelect={() => setOpen(false)} />
      </DialogContent>
    </Dialog>
  );
}
