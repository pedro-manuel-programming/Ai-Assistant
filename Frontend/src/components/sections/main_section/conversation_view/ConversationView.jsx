import EmptyChatState from "../empty_chat_state/EmptyChatState.jsx";
import ChatRound from "../chat_round/ChatRound.jsx";
import ErrorNotification from "../error_notification/ErrorNotification.jsx";
import MarkdownAnswer from "../markdown_answer/MarkdownAnswer.jsx";
import AssistantMedia from "../assistant_media/AssistantMedia.jsx";
import AssistantApp from "../assistant_app/AssistantApp.jsx";

export default function ConversationView({
  api,
  history,
  response,
  responseMedia,
  responseApps = [],
  sending,
  error,
  errorClosing,
  messagesRef,
  showJumpToLatest,
  onScroll,
  onJumpToLatest,
  onCloseError,
}) {
  return (
    <div className="relative min-h-0 flex-1">
      <div
        ref={messagesRef}
        onScroll={onScroll}
        className="conversation-scroll h-full overflow-y-auto p-6"
      >
        <div className="mx-auto grid max-w-3xl gap-6 pb-20 pt-20">
          {!history.length && !response && !responseMedia?.length && !responseApps.length && <EmptyChatState />}
          {history.map((round, index) => (
            <ChatRound
              api={api}
              key={`${index}-${round.question?.content}`}
              round={round}
            />
          ))}
          {sending && !response && !responseMedia?.length && !responseApps.length && (
            <div className="response-pending" role="status" aria-label="Waiting for response">
              <span className="response-pending-dot" />
              <span className="response-pending-dot" />
              <span className="response-pending-dot" />
            </div>
          )}
          {(response || responseMedia?.length > 0 || responseApps.length > 0) && (
            <div className="chat-message-enter">
              {response && (
                <div className="response-text-enter">
                  <MarkdownAnswer api={api} content={response} />
                </div>
              )}
              {responseMedia?.length > 0 && (
                <div className="response-media-enter">
                  <AssistantMedia api={api} media={responseMedia} />
                </div>
              )}
              {responseApps.map((app, index) => <AssistantApp key={`${app.toolName || "app"}-${index}`} app={app} api={api} />)}
              <span
                className="typing-cursor"
                aria-label="Response is streaming"
              />
            </div>
          )}
        </div>
        {error && (
          <ErrorNotification
            message={error}
            closing={errorClosing}
            onClose={onCloseError}
          />
        )}
      </div>
      <div className="pointer-events-none absolute left-0 right-0 top-0 h-16 bg-gradient-to-b from-[var(--color-background)] via-[color-mix(in_srgb,var(--color-background)_80%,transparent)] to-transparent" />
      <div className="pointer-events-none absolute bottom-0 left-0 right-0 h-16 bg-gradient-to-t from-[var(--color-background)] via-[color-mix(in_srgb,var(--color-background)_80%,transparent)] to-transparent" />
      {showJumpToLatest && (
        <button
          type="button"
          onClick={onJumpToLatest}
          className="absolute bottom-5 left-1/2 z-10 -translate-x-1/2 rounded-full border border-[var(--color-border)] bg-[var(--color-surface)] px-3 py-1.5 text-xs text-[var(--color-text-muted)] shadow-lg hover:bg-[var(--color-surface-hover)] hover:text-[var(--color-text)]"
        >
          Jump to latest
        </button>
      )}
    </div>
  );
}
