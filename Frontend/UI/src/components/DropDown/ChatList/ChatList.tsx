import { Button } from "@/components/ui/button";
import {
  Accordion,
  AccordionContent,
  AccordionItem,
  AccordionTrigger,
} from "@/components/ui/accordion";
import { useApp } from "@/logic/AppContext";
import { useEffect, useState } from "react";
import ChatMoreButton from "@/components/Buttons/ChatMore/ChatMoreButton";

export default function ChatList() {
  const { workspace } = useApp();
  const [selectedChatId, setSelectedChatId] = useState<number | null>(workspace.current_chat);
  const [visibleCount, setVisibleCount] = useState(15);
  useEffect(() => setSelectedChatId(workspace.current_chat), [workspace.current_chat]);
  useEffect(() => setVisibleCount(15), [workspace.current_lab]);
  const chats = Array.from(workspace.chats.values()).sort((first, second) => {
    const firstDate = new Date(String(first.lastActivityDate || first.createdDate || 0)).getTime();
    const secondDate = new Date(String(second.lastActivityDate || second.createdDate || 0)).getTime();
    return secondDate - firstDate || second.id - first.id;
  });

  return (
    <Accordion className="w-full text-foreground"
        defaultValue={["chats"]}>
        <AccordionItem value="chats" className="border-0">
        <AccordionTrigger className="w-full items-center gap-2 px-2 py-2 text-xs font-semibold tracking-wide text-muted-foreground hover:no-underline">
          Recent chats
        </AccordionTrigger>
        <AccordionContent className="group-data-[collapsible=icon]:hidden">
          <div className="flex flex-col gap-1 pt-0">
            {chats.length === 0 ? (
              <p className="px-1 py-2 text-xs text-[#83786c]">No chats yet.</p>
            ) : chats.slice(0, visibleCount).map((chat) => (
              <div
                key={chat.id}
                 className={`group/chat-row flex w-full items-center border-l-2 pr-1 transition-colors ${
                  Number(selectedChatId) === Number(chat.id) ? "border-ring bg-accent" : "border-transparent hover:bg-muted"
                }`}
              >
                <Button
                  type="button"
                  variant="ghost"
                  aria-current={Number(selectedChatId) === Number(chat.id) || undefined}
                  className={`h-9 min-w-0 flex-1 justify-start rounded-none px-2 text-left hover:bg-transparent dark:hover:bg-transparent ${
                    Number(selectedChatId) === Number(chat.id)
                      ? "font-semibold text-accent-foreground"
                      : "text-[#665b50] hover:bg-transparent hover:text-[#3f345f]"
                  }`}
                   onClick={() => { setSelectedChatId(chat.id); void workspace.setCurrentChat(chat.id); }}
                >
                  <span className="truncate">{chat.name || `Chat ${chat.id}`}</span>
                </Button>
                <ChatMoreButton
                  userId={workspace.userId}
                  labId={workspace.current_lab}
                  chatId={chat.id}
                />
              </div>
            ))}
            {visibleCount < chats.length && (
              <Button type="button" variant="outline" onClick={() => setVisibleCount((count) => Math.min(count + 10, chats.length))} className="mt-1 h-9 w-full rounded-lg text-xs text-muted-foreground">
                Show more
              </Button>
            )}
            {visibleCount > 15 && (
              <Button type="button" variant="ghost" onClick={() => setVisibleCount(15)} className="h-8 w-full rounded-lg text-xs text-muted-foreground">
                Show less
              </Button>
            )}
          </div>
        </AccordionContent>
      </AccordionItem>
    </Accordion>
  );
}
