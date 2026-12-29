import { Paperclip } from "lucide-react";
import { Button } from "@/components/ui/button";

interface AttachFilesProps {
  onClick?: () => void;
}

export default function AttachFiles({ onClick }: AttachFilesProps) {
  return (
    <Button
      type="button"
      variant="ghost"
      size="icon-lg"
      aria-label="Attach files"
      className="rounded-xl text-[#665b50] hover:bg-[#f2efff] hover:text-[#4b3f72]"
      onClick={onClick}
    >
      <Paperclip className="size-4" />
    </Button>
  );
}
