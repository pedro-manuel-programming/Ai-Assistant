import DocumentDropzone from "@/components/Dropzone/DocumentDropzone/DocumentDropzone";
import { useApp } from "@/logic/AppContext";
import { chatStore, useChat } from "@/logic/ChatContext";
import UserMessage from "@/components/response/UserMessage";
import AssistantResponse from "@/components/response/AssistantResponse";
import NoLabMessage from "@/components/response/NoLabMessage";
import { SidebarTrigger } from "@/components/ui/sidebar";
import { Fragment, useLayoutEffect, useRef } from "react";

export default function CenterSection() {
  const { workspace } = useApp();
  const chat = useChat();
  const messagesScrollRef = useRef<HTMLElement>(null);

  useLayoutEffect(() => {
    const element = messagesScrollRef.current;
    if (element) element.scrollTop = element.scrollHeight;
  }, [
    chat.currentChat[chat.currentChat.length - 1]?.id,
    chat.currentChat[chat.currentChat.length - 1]?.response,
  ]);

  return (
    <section ref={messagesScrollRef} className="center-scroll-area flex h-dvh min-w-0 flex-1 flex-col overflow-y-auto overscroll-y-none">
      <header className="sticky top-0 z-20 flex shrink-0 items-center gap-3 border-b border-border bg-background px-3 py-2 md:hidden">
        <SidebarTrigger size="icon-lg" />
        <span className="truncate font-semibold text-accent-foreground">
          {workspace.current_lab === null ? "Harnness" : workspace.labs.get(workspace.current_lab)?.name}
        </span>
      </header>
      <div className="mx-auto flex w-full max-w-[52rem] grow shrink-0 flex-col px-4 pt-10 pb-16 sm:px-8">
        <div className="grid grow grid-cols-1">
        {workspace.current_lab === null ? (
          <NoLabMessage
            title="No lab selected"
            description="Choose a lab from Workspace to start a conversation."
          />
        ) : workspace.current_chat === null && !chat.currentChat.length ? (
          <NoLabMessage
            title="What would you like to explore?"
            description="Start a conversation below or pick up a recent chat."
          />
        ) : <div className="flex min-h-full flex-col gap-5">
          {chat.currentChat.map((block, index) => (
            <Fragment key={block.id}>
              <UserMessage message={block.question} />
              <AssistantResponse
                response={block.response}
                media={block.media}
                apps={block.apps}
                isResponding={chat.isResponding && index === chat.currentChat.length - 1}
              />
            </Fragment>
          ))}
        </div>}
        </div>
      </div>
      <div className="sticky bottom-0 z-20 mx-auto w-full max-w-[52rem] shrink-0 px-3 pb-4 sm:px-8 sm:pb-7">
        <div className="space-y-3">
          <DocumentDropzone
            compact
            messageInput
            files={chat.multimediaFiles}
            onFilesChange={(files) => chatStore.set({ multimediaFiles: files })}
            message={chat.messageText}
            onMessageChange={(message) => chatStore.set({ messageText: message })}
          />
        </div>
      </div>
    </section>
  );
}
