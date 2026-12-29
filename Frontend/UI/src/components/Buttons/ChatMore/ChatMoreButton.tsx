import { BarChart3, MoreHorizontal, Pencil, SlidersHorizontal, TextQuote, Trash2 } from "lucide-react";
import { useState } from "react";
import { Button } from "@/components/ui/button";
import {
  DropdownMenu,
  DropdownMenuContent,
  DropdownMenuItem,
  DropdownMenuTrigger,
} from "@/components/ui/dropdown-menu";
import { useApp } from "@/logic/AppContext";
import ChatSettingsDialog from "@/components/Buttons/ChatSettings/ChatSettingsDialog";
import ChatUsageDialog from "@/components/Buttons/ChatUsage/ChatUsageDialog";
import RenameChatDialog from "@/components/Buttons/RenameChat/RenameChatDialog";
import ChatPromptsDialog from "@/components/Buttons/ChatPrompts/ChatPromptsDialog";

interface ChatMoreButtonProps {
  userId: number | null;
  labId: number | null;
  chatId: number;
}

export default function ChatMoreButton({ userId, labId, chatId }: ChatMoreButtonProps) {
  const { deleteChat, workspace } = useApp();
  const [settingsOpen, setSettingsOpen] = useState(false);
  const [usageOpen, setUsageOpen] = useState(false);
  const [renameOpen, setRenameOpen] = useState(false);
  const [promptsOpen, setPromptsOpen] = useState(false);

  const handleDelete = async () => {
    if (userId === null || labId === null) return;
    try {
      await deleteChat(chatId);
    } catch (error) {
      console.error("Unable to delete chat:", error);
    }
  };

  return (
    <>
    <DropdownMenu>
      <DropdownMenuTrigger
        render={
          <Button
            type="button"
            variant="ghost"
            size="icon-sm"
            aria-label="More chat actions"
            className="shrink-0 rounded-lg text-[#83786c] opacity-0 transition-opacity group-hover/chat-row:opacity-100 group-focus-within/chat-row:opacity-100 hover:bg-[#f2efff] hover:text-[#4b3f72]"
          >
            <MoreHorizontal className="size-4" />
          </Button>
        }
      />
      <DropdownMenuContent side="right" align="start" className="w-auto min-w-36 space-y-1 border border-[#e6dfd2] bg-[#fffdf8] text-[#665b50] shadow-lg">
        <DropdownMenuItem variant="destructive" onClick={handleDelete} className="text-red-600 hover:bg-red-50 focus:bg-red-50 focus:text-red-700">
          <Trash2 />
          Delete chat
        </DropdownMenuItem>
        <DropdownMenuItem onClick={() => setSettingsOpen(true)} className="text-[#665b50] hover:bg-[#f2efff] focus:bg-[#f2efff] focus:text-[#4b3f72]"><SlidersHorizontal />Chat settings</DropdownMenuItem>
        <DropdownMenuItem onClick={() => setUsageOpen(true)} className="text-[#665b50] hover:bg-[#f2efff] focus:bg-[#f2efff] focus:text-[#4b3f72]"><BarChart3 />Usage</DropdownMenuItem>
        <DropdownMenuItem onClick={() => setPromptsOpen(true)} className="text-[#665b50] hover:bg-[#f2efff] focus:bg-[#f2efff] focus:text-[#4b3f72]"><TextQuote />System prompts</DropdownMenuItem>
        <DropdownMenuItem onClick={() => setRenameOpen(true)} className="text-[#665b50] hover:bg-[#f2efff] focus:bg-[#f2efff] focus:text-[#4b3f72]"><Pencil />Rename chat</DropdownMenuItem>
      </DropdownMenuContent>
    </DropdownMenu>
    <ChatSettingsDialog chat={workspace.chats.get(chatId)} open={settingsOpen} onOpenChange={setSettingsOpen} />
    <ChatUsageDialog chatId={chatId} chatName={workspace.chats.get(chatId)?.name} open={usageOpen} onOpenChange={setUsageOpen} />
    <RenameChatDialog chat={workspace.chats.get(chatId)} open={renameOpen} onOpenChange={setRenameOpen} />
    <ChatPromptsDialog chatId={chatId} labId={labId} open={promptsOpen} onOpenChange={setPromptsOpen} />
    </>
  );
}
