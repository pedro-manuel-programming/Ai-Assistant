import { Brain, Check } from "lucide-react";
import { useState } from "react";
import { Button } from "@/components/ui/button";
import { Dialog, DialogContent, DialogDescription, DialogHeader, DialogTitle, DialogTrigger } from "@/components/ui/dialog";
import DecisionModelPickerPopup from "./DecisionModelPickerPopup";

interface DecisionModelPickerBtProps { value: string; onChange: (value: string) => void }

export default function DecisionModelPickerBt({ value, onChange }: DecisionModelPickerBtProps) {
  const [open, setOpen] = useState(false);
  return <Dialog open={open} onOpenChange={setOpen}>
    <DialogTrigger render={<Button type="button" variant="ghost" className="h-10 w-full justify-between rounded-xl border border-[#e6dfd2] bg-[#faf8f4] px-3 text-left text-[#665b50] hover:bg-[#f2efff] hover:text-[#4b3f72]"><span className="flex min-w-0 items-center gap-2"><Brain className="size-4 shrink-0" /><span className="truncate">{value || "Choose decision model"}</span></span><Check className="size-4 shrink-0 opacity-50" /></Button>} />
    <DialogContent className="max-h-[90vh] w-[94vw] max-w-[40rem] border-[#e6dfd2] bg-[#fffdf8] shadow-2xl shadow-[#51483c]/15 sm:max-w-[40rem]">
      <DialogHeader><DialogTitle>Decision Model Picker</DialogTitle><DialogDescription>Choose the model used for tool and context pruning.</DialogDescription></DialogHeader>
      <DecisionModelPickerPopup value={value} onSelect={(model) => { onChange(model); setOpen(false); }} />
    </DialogContent>
  </Dialog>;
}
