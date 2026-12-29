import { MessageSquarePlus } from "lucide-react";
import { Button } from "@/components/ui/button";
import { useApp } from "@/logic/AppContext";

export default function NewChat() {
  const { newChat } = useApp();

  return (
    <Button
      type="button"
      aria-label="New chat"
      onClick={newChat}
      className="mb-4 h-10 w-full justify-start gap-2.5 rounded-xl bg-[#4b3f72] px-3 font-semibold text-white shadow-sm group-data-[collapsible=icon]:size-9 group-data-[collapsible=icon]:justify-center group-data-[collapsible=icon]:px-0"
    >
      <MessageSquarePlus strokeWidth={2.5} />
      <span className="group-data-[collapsible=icon]:hidden">New chat</span>
    </Button>
  );
}
