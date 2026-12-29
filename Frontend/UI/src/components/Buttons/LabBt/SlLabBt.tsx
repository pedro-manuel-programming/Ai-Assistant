import { Check, FlaskConical, Settings } from "lucide-react";
import { Button } from "@/components/ui/button";
import type { WorkspaceItem } from "@/logic/AppContext";

interface LabButtonProps {
  lab: WorkspaceItem;
  isCurrent: boolean;
  onSelect: () => void;
  onSettings: () => void;
}

const formatLabName = (name: string | undefined, id: number) => {
  const label = name || `Lab ${id}`;
  return label.charAt(0).toUpperCase() + label.slice(1);
};

export default function SlLabBt({ lab, isCurrent, onSelect, onSettings }: LabButtonProps) {
  const name = formatLabName(lab.name, lab.id);
  const description = typeof lab.description === "string" ? lab.description.trim() : "";
  return (
    <div className={`flex min-w-0 items-center rounded-xl border pr-2 transition-colors ${isCurrent
      ? "border-ring/50 bg-accent"
      : "border-transparent hover:bg-muted"}`}>
      <button type="button" aria-current={isCurrent || undefined} onClick={onSelect}
        className="flex min-w-0 flex-1 items-center gap-3 rounded-xl p-3 text-left sm:gap-4 sm:p-4">
        <span className={`grid size-10 shrink-0 place-items-center rounded-xl ${isCurrent
          ? "bg-primary text-white" : "bg-muted text-muted-foreground"}`}>
          <FlaskConical className="size-5" />
        </span>
        <span className="min-w-0 flex-1 [overflow-wrap:anywhere]">
          <span className="block text-base font-semibold leading-snug text-[#29252d]">{name}</span>
          {description && <span className="mt-1 line-clamp-2 text-sm text-[#83786c]">{description}</span>}
        </span>
        {isCurrent && <span className="flex shrink-0 items-center gap-1 text-xs font-semibold text-[#4b3f72]">
          <Check className="size-4" /><span className="hidden sm:inline">Current</span>
        </span>}
      </button>
      <Button type="button" variant="ghost" size="icon-lg" aria-label={`Settings for ${name}`}
        className="size-10 rounded-xl text-[#665b50] hover:bg-muted" onClick={onSettings}>
        <Settings className="size-5" />
      </Button>
    </div>
  );
}
