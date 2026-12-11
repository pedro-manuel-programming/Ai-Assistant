import styles from "./MainBlock.module.css";
import { useEffect, useRef, useState } from "react";
import ReactMarkdown from "react-markdown";
import remarkGfm from "remark-gfm";
import { LuCode, LuDownload, LuFile, LuFileImage, LuFileSpreadsheet, LuFileText, LuMail, LuPalette } from "react-icons/lu";
import ChatInput from "../../input/chat_input/ChatInput.jsx";
import ModelPicker from "../../input/model_picker/ModelPicker.jsx";

export default function MainBlock({ api, userData, localData }) {
  const [response, setResponse] = useState("");
  const [sending, setSending] = useState(false);
  const [error, setError] = useState("");
  const [history, setHistory] = useState(localData.currentChatHistory);
  const [showJumpToLatest, setShowJumpToLatest] = useState(false);
  const loadedHistoryKey = useRef(null);
  const messagesRef = useRef(null);
  const stickToBottom = useRef(true);

  useEffect(() => {
    const messages = messagesRef.current;
    if (messages && stickToBottom.current) messages.scrollTo({ top: messages.scrollHeight, behavior: "smooth" });
  }, [history, response]);

  const handleMessagesScroll = () => {
    const messages = messagesRef.current;
    if (!messages) return;
    const atBottom = messages.scrollHeight - messages.scrollTop - messages.clientHeight < 80;
    stickToBottom.current = atBottom;
    setShowJumpToLatest(!atBottom);
  };

  const jumpToLatest = () => {
    stickToBottom.current = true;
    setShowJumpToLatest(false);
    messagesRef.current?.scrollTo({ top: messagesRef.current.scrollHeight, behavior: "smooth" });
  };

  useEffect(() => {
    const loadHistory = async data => {
      setHistory(data.currentChatHistory);
      if (!data.currentChat || !data.currentUserLab) return;

      const historyKey = `${data.currentUserLab.id}:${data.currentChat.id}:${data.chatSelectionToken}`;
      if (loadedHistoryKey.current === historyKey) return;
      loadedHistoryKey.current = historyKey;
      const requestedHistory = data.currentChatHistory;
      const requestedChatId = data.currentChat.id;
      const requestedLabId = data.currentUserLab.id;
      try {
        const nextHistory = await api.chats.getHistory(
          userData.userId,
          data.currentUserLab.id,
          data.currentChat.id
        );
        if (localData.currentChat?.id !== requestedChatId
          || localData.currentUserLab?.id !== requestedLabId
          || localData.currentChatHistory !== requestedHistory) return;
        localData.setCurrentChatHistory(nextHistory);
      } catch (cause) {
        setError(cause.message);
      }
    };

    const unsubscribe = localData.subscribe(data => void loadHistory(data));
    void loadHistory(localData);
    return unsubscribe;
  }, [api, localData, userData]);
  const sendMessage = async (userPrompt, files = []) => {
    const lab = localData.currentUserLab;
    const model = localData.currentModel;
    if (sending) return;
    if (!model || !lab) {
      setError("Select a lab and model before sending a message.");
      return;
    }
    setSending(true);
    stickToBottom.current = true;
    setShowJumpToLatest(false);
    setError("");
    setResponse("");
    let responseText = "";
    try {
      let chat = localData.currentChat;
      if (!chat) {
        const suffix = globalThis.crypto?.randomUUID?.().slice(0, 8)
          || Math.random().toString(36).slice(2, 10);
        chat = await api.chats.create(userData.userId, lab.id, {
          name: `Chat ${suffix}`
        });
        const updatedLab = userData.addChatToLab(lab.id, chat);
        localData.setCurrentUserLab(updatedLab || { ...lab, chats: [...(lab.chats || []), chat] });
        localData.changeCurrentChat(chat);
      }

      const request = {
        path: "open-ai/open_router",
        model,
        userPrompt,
        profile: lab.name,
        chatId: chat.id,
        filters: ["full-chat"]
      };
      const attachments = files.map(file => ({
        reference: file.name,
        path: `/attachments/chat-${chat.id}/${encodeURIComponent(file.name)}`,
        uploaded: true,
        document: true
      }));
      localData.addChatHistoryRound(userPrompt, null, attachments);
      const uploadPromise = lab.documentsUrlUploader && files.length > 0
        ? uploadDocuments(lab.documentsUrlUploader, files)
        : Promise.resolve();
      const stream = files.length > 0
        ? api.llm.userCallMultipart(request, files)
        : api.llm.userCall(request);
      for await (const chunk of stream) {
        const text = chunk?.text || "";
        responseText += text;
        setResponse(responseText);
      }
      await api.chats.addRound(userData.userId, lab.id, chat.id, {
        questionContent: userPrompt,
        responseContent: responseText,
        attachments
      });
      await uploadPromise;
      localData.updateLastChatHistoryResponse(responseText);
      setResponse("");
    } catch (cause) {
      setError(cause.message);
    } finally {
      setSending(false);
    }
  };

  return (
    <section className={`${styles.root} flex min-w-0 flex-1 flex-col`}>
      <div className="relative min-h-0 flex-1">
        <div ref={messagesRef} onScroll={handleMessagesScroll} className="h-full overflow-y-auto p-6">
          <div className="mx-auto grid max-w-3xl gap-6 pb-20 pt-20">
            {!history.length && !response && <div className="empty-chat-state">
              <h1>What&apos;s on the agenda today?</h1>
              <div className="empty-chat-suggestions">
                <p><LuMail className="suggestion-icon suggestion-icon-mail" aria-hidden="true" /> Summarize my college emails weekly, highlighting deadlines, schedule changes, and required...</p>
                <p><LuCode className="suggestion-icon suggestion-icon-code" aria-hidden="true" /> Help me design and build a clean programming project, explaining each step and tradeoff...</p>
                <p><LuPalette className="suggestion-icon suggestion-icon-art" aria-hidden="true" /> Create a visual concept for a 3D scene with image references, lighting, and artistic direction...</p>
              </div>
            </div>}
            {history.map((round, index) => (
              <div key={`${index}-${round.question?.content}`} className="chat-message-enter grid gap-3">
                {round.question?.content && <div className="ml-auto grid max-w-[85%] gap-2">
                  {round.question.attachments?.length > 0 && <AttachmentList attachments={round.question.attachments} />}
                  <p className="rounded-2xl bg-[var(--color-surface-elevated)] px-4 py-3 text-[var(--color-text)]">{round.question.content}</p>
                </div>}
                {round.response?.content && <MarkdownAnswer content={round.response.content} />}
              </div>
            ))}
            {response && <div className="chat-message-enter"><MarkdownAnswer content={response} /><span className="typing-cursor" aria-label="Response is streaming" /></div>}
          </div>
          {error && <p role="alert" className="toast mx-auto max-w-3xl rounded-lg border border-[var(--color-danger)]/30 bg-[var(--color-surface-elevated)] px-3 py-2 text-sm text-[var(--color-danger)]">{error}</p>}
        </div>
        <div className="pointer-events-none absolute left-0 right-0 top-0 h-16 bg-gradient-to-b from-[var(--color-background)] via-[color-mix(in_srgb,var(--color-background)_80%,transparent)] to-transparent" />
        <div className="pointer-events-none absolute bottom-0 left-0 right-0 h-16 bg-gradient-to-t from-[var(--color-background)] via-[color-mix(in_srgb,var(--color-background)_80%,transparent)] to-transparent" />
        {showJumpToLatest && <button type="button" onClick={jumpToLatest} className="absolute bottom-5 left-1/2 z-10 -translate-x-1/2 rounded-full border border-[var(--color-border)] bg-[var(--color-surface)] px-3 py-1.5 text-xs text-[var(--color-text-muted)] shadow-lg hover:bg-[var(--color-surface-hover)] hover:text-[var(--color-text)]">Jump to latest</button>}
      </div>
      <div className="mx-auto w-full max-w-3xl p-4 bg-transparent">
        <ChatInput
          disabled={sending}
          onSend={sendMessage}
          leading={<ModelPicker api={api} localData={localData} onError={setError} />}
        />
      </div>
    </section>
  );
}

async function uploadDocuments(uploadUrl, files) {
  const form = new FormData();
  files.forEach(file => form.append("file", file));
  const response = await fetch(uploadUrl, { method: "POST", body: form });
  if (!response.ok) throw new Error(`Document upload failed with status ${response.status}`);
}

function AttachmentList({ attachments }) {
  const [open, setOpen] = useState(false);
  const visible = attachments.slice(0, 2);
  const download = attachment => {
    if (!attachment.path) return;
    const link = document.createElement("a");
    link.href = attachment.path;
    link.download = attachment.reference;
    link.target = "_blank";
    link.rel = "noreferrer";
    link.click();
  };

  return (
    <div className="relative flex flex-wrap justify-end gap-1">
      {visible.map(attachment => <AttachmentButton key={attachment.reference} attachment={attachment} onDownload={download} />)}
      {attachments.length > 2 && <button type="button" onClick={() => setOpen(value => !value)} className="rounded-lg bg-[var(--color-surface-elevated)] px-2 py-1 text-xs text-[var(--color-text-muted)] hover:text-[var(--color-text)]">+{attachments.length - 2} more</button>}
      {open && <div className="absolute right-0 top-full z-30 mt-2 grid w-64 gap-1 rounded-xl border border-[var(--color-border)] bg-[var(--color-surface)] p-2 shadow-xl">
        {attachments.map(attachment => <AttachmentButton key={attachment.reference} attachment={attachment} onDownload={download} />)}
      </div>}
    </div>
  );
}

function AttachmentButton({ attachment, onDownload }) {
  const Icon = attachmentIcon(attachment.reference);
  return (
    <button type="button" onClick={() => onDownload(attachment)} disabled={!attachment.path} className="flex max-w-56 items-center gap-2 rounded-lg bg-[var(--color-surface-elevated)] px-2 py-1 text-left text-xs text-[var(--color-text-muted)] hover:text-[var(--color-text)] disabled:cursor-not-allowed disabled:opacity-60">
      <Icon className="h-4 w-4 shrink-0 text-[var(--color-accent)]" aria-hidden="true" />
      <span className="min-w-0 flex-1 truncate">{attachment.reference}</span>
      {attachment.path && <LuDownload className="h-3.5 w-3.5 shrink-0" aria-hidden="true" />}
    </button>
  );
}

function attachmentIcon(reference) {
  const extension = reference.split(".").pop()?.toLowerCase();
  if (["png", "jpg", "jpeg", "gif", "webp", "svg"].includes(extension)) return LuFileImage;
  if (["csv", "xls", "xlsx"].includes(extension)) return LuFileSpreadsheet;
  if (["txt", "md", "pdf", "doc", "docx"].includes(extension)) return LuFileText;
  return LuFile;
}

function MarkdownAnswer({ content }) {
  return (
    <div className="markdown-answer px-1 py-2 text-[var(--color-text)]">
      <ReactMarkdown remarkPlugins={[remarkGfm]}>{content}</ReactMarkdown>
    </div>
  );
}
