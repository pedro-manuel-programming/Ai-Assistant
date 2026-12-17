import AttachmentList from "../attachment_list/AttachmentList.jsx";
import MarkdownAnswer from "../markdown_answer/MarkdownAnswer.jsx";
import AssistantMedia from "../assistant_media/AssistantMedia.jsx";
import AssistantApp from "../assistant_app/AssistantApp.jsx";

export default function ChatRound({ round, api }) {
  return (
    <div className="chat-message-enter grid gap-3">
      {round.question?.content && (
        <div className="ml-auto grid max-w-[85%] gap-2">
          {round.question.attachments?.length > 0 && (
            <AttachmentList attachments={round.question.attachments} />
          )}
          <p className="rounded-2xl bg-[var(--color-surface-elevated)] px-4 py-3 text-[var(--color-text)]">
            {round.question.content}
          </p>
        </div>
      )}
      {round.response && (
        <div className="grid gap-3">
          {round.response.content && <MarkdownAnswer api={api} content={round.response.content} />}
          <AssistantMedia api={api} media={round.response.media} />
          {(round.response.mcp_apps || round.response.mcpApps || (round.response.mcp_app ? [round.response.mcp_app] : [])).map((app, index) => (
            <AssistantApp
              key={`${app.toolName || "app"}-${index}`}
              app={app}
              api={api}
            />
          ))}
        </div>
      )}
    </div>
  );
}
