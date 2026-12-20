import styles from "./MainSection.module.css";
import { useEffect, useRef, useState } from "react";
import ChatComposer from "../chat_composer/ChatComposer.jsx";
import ConversationView from "../conversation_view/ConversationView.jsx";

// Logic component: owns chat state, streaming, persistence, and orchestration.
export default function MainSection({ api, userData, localData }) {
  const [response, setResponse] = useState("");
  const [responseMedia, setResponseMedia] = useState([]);
  const [responseApps, setResponseApps] = useState([]);
  const [responseInputTokens, setResponseInputTokens] = useState(0);
  const [responseOutputTokens, setResponseOutputTokens] = useState(0);
  const [sending, setSending] = useState(false);
  const [error, setError] = useState("");
  const [errorClosing, setErrorClosing] = useState(false);
  const [history, setHistory] = useState(localData.currentChatHistory);
  const [showJumpToLatest, setShowJumpToLatest] = useState(false);
  const loadedHistoryKey = useRef(null);
  const messagesRef = useRef(null);
  const stickToBottom = useRef(true);

  // Automatically fades error notifications out after five seconds.
  useEffect(() => {
    if (!error) return undefined;
    setErrorClosing(false);
    const timeout = window.setTimeout(() => {
      setErrorClosing(true);
      window.setTimeout(() => setError(""), 280);
    }, 5000);
    return () => window.clearTimeout(timeout);
  }, [error]);

  // Starts the close animation for an error notification.
  const closeError = () => {
    setErrorClosing(true);
    window.setTimeout(() => setError(""), 280);
  };

  // Keeps the conversation viewport at the newest message while appropriate.
  useEffect(() => {
    const messages = messagesRef.current;
    if (messages && stickToBottom.current)
      messages.scrollTo({ top: messages.scrollHeight, behavior: "smooth" });
  }, [history, response]);

  // Tracks whether the user is near the bottom of the conversation.
  const handleMessagesScroll = () => {
    const messages = messagesRef.current;
    if (!messages) return;
    const atBottom =
      messages.scrollHeight - messages.scrollTop - messages.clientHeight < 80;
    stickToBottom.current = atBottom;
    setShowJumpToLatest(!atBottom);
  };

  // Returns the conversation viewport to its latest message.
  const jumpToLatest = () => {
    stickToBottom.current = true;
    setShowJumpToLatest(false);
    messagesRef.current?.scrollTo({
      top: messagesRef.current.scrollHeight,
      behavior: "smooth",
    });
  };

  // Subscribes to local-data changes and loads the selected chat history.
  useEffect(() => {
    // Loads remote history only when the selected chat changes.
    const loadHistory = async (data) => {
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
          data.currentChat.id,
        );
        if (
          localData.currentChat?.id !== requestedChatId ||
          localData.currentUserLab?.id !== requestedLabId ||
          localData.currentChatHistory !== requestedHistory
        )
          return;
        localData.setCurrentChatHistory(nextHistory);
      } catch (cause) {
        setError(cause.message);
      }
    };
    const unsubscribe = localData.subscribe((data) => void loadHistory(data));
    void loadHistory(localData);
    return unsubscribe;
  }, [api, localData, userData]);

  // Creates a chat when needed, streams the model response, and persists the round.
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
    setResponseMedia([]);
    setResponseApps([]);
    setResponseInputTokens(0);
    setResponseOutputTokens(0);
    let responseText = "";
    let inputTokens = 0;
    let outputTokens = 0;
      let generatedMedia = [];
      let generatedApps = [];
    try {
      let chat = localData.currentChat;
      let nameGeneration = Promise.resolve(null);
      let renamePromise = Promise.resolve(null);
      if (!chat) {
        chat = {
          ...(await api.chats.create(userData.userId, lab.id, { name: "New chat" })),
          naming: true,
        };
        const updatedLab = userData.addChatToLab(lab.id, chat);
        localData.setCurrentUserLab(
          updatedLab || { ...lab, chats: [...(lab.chats || []), chat] },
        );
        localData.changeCurrentChat(chat);
        nameGeneration = generateChatName(api, lab.chatNameNominator || model, userPrompt);
        renamePromise = nameGeneration
          .then((generatedName) => generatedName
            ? persistChatName(api, userData, localData, lab, chat, generatedName)
            : finishChatNaming(userData, localData, lab, chat))
          .catch(() => finishChatNaming(userData, localData, lab, chat));
      }
      const request = {
        path: "open-ai/open_router",
        model,
        userPrompt,
        profile: lab.name,
        chatId: chat.id,
        filters: ["full-chat"],
        pruneContext: chat.contextDecisionPruning === true,
        pruneTools: chat.toolDecisionPruning === true,
        pruneSkills: chat.skillDecisionPruning === true,
      };
      let attachments = [];
      if (files.length > 0) {
        const localStorageRoute = !lab.documentsUrlUploader ||
          lab.documentsUrlUploader.startsWith("/users/");
        if (localStorageRoute) {
          const storedFiles = await Promise.all(
            files.map((file) => api.files.upload(userData.userId, lab.id, file)),
          );
          attachments = storedFiles.map((stored, index) => ({
            reference: stored.name || files[index].name,
            path: api.files.downloadUrl(userData.userId, lab.id, stored.name || files[index].name),
            uploaded: true,
            document: true,
          }));
        } else {
          attachments = files.map((file) => ({
            reference: file.name,
            path: lab.documentsUrlDownloader || lab.documentsUrlUploader,
            uploaded: true,
            document: true,
          }));
          await uploadDocuments(api, lab.documentsUrlUploader, files);
        }
      }
      localData.addChatHistoryRound(userPrompt, null, attachments);
      const stream =
        files.length > 0
          ? api.llm.userCallMultipart(request, files)
          : api.llm.userCall(request);
      for await (const chunk of stream) {
        const text = chunk?.text || "";
        if (chunk?.media?.length) {
          const existing = new Set(generatedMedia.map((item) => `${item.mediaType}:${item.data || item.url}`));
          generatedMedia = [
            ...generatedMedia,
            ...chunk.media.filter((item) => !existing.has(`${item.mediaType}:${item.data || item.url}`)),
          ];
          setResponseMedia(generatedMedia);
        }
        const apps = chunk?.mcp_apps || chunk?.mcpApps || [];
        if (apps.length || chunk?.mcp_app) {
          generatedApps = [...generatedApps, ...(apps.length ? apps : [chunk.mcp_app])];
          setResponseApps(generatedApps);
        }
        if (chunk?.input_tokens) {
          inputTokens = chunk.input_tokens;
          setResponseInputTokens(inputTokens);
        }
        if (chunk?.output_tokens) {
          outputTokens = chunk.output_tokens;
          setResponseOutputTokens(outputTokens);
        }
        const deniedMatch = text.match(
          /Tool execution (?:denied|was not allowed):\s*(.+)/i,
        );
        if (deniedMatch) {
          const visibleText = text.slice(0, deniedMatch.index);
          responseText += visibleText;
          setResponse(responseText);
          setError(
            `Tool execution was denied: ${deniedMatch[1].replaceAll("__", " ")}`,
          );
          continue;
        }
        responseText += text;
        setResponse(responseText);
      }
      const responseId = await api.chats.addRound(userData.userId, lab.id, chat.id, {
        questionContent: userPrompt,
        responseContent: responseText,
        model,
        inputTokens,
        outputTokens,
        attachments,
        media: generatedMedia,
        mcp_apps: generatedApps,
      });
      void renamePromise;
      localData.updateLastChatHistoryResponse(responseText, generatedMedia, generatedApps, responseId, inputTokens, outputTokens);
      setResponse("");
      setResponseMedia([]);
      setResponseApps([]);
    } catch (cause) {
      setError(cause.message);
    } finally {
      setSending(false);
    }
  };

  return (
    <section className={`${styles.root} flex min-w-0 flex-1 flex-col`}>
      <ConversationView
        api={api}
        history={history}
        response={response}
        responseMedia={responseMedia}
        responseApps={responseApps}
        responseInputTokens={responseInputTokens}
        responseOutputTokens={responseOutputTokens}
        sending={sending}
        error={error}
        errorClosing={errorClosing}
        messagesRef={messagesRef}
        showJumpToLatest={showJumpToLatest}
        onScroll={handleMessagesScroll}
        onJumpToLatest={jumpToLatest}
        onCloseError={closeError}
      />
      <ChatComposer
        api={api}
        localData={localData}
        sending={sending}
        onSend={sendMessage}
        onError={setError}
      />
    </section>
  );
}

function mergeMcpApps(current, next) {
  if (!current) return next;
  if (!next) return current;
  const body = (html) => {
    if (!html) return "";
    const match = html.match(/<body[^>]*>([\s\S]*?)<\/body>/i);
    return match ? match[1] : html;
  };
  return {
    ...next,
    content: `<!doctype html><html><body>${body(current.content)}<div class="mcp-app-formula"></div>${body(next.content)}</body></html>`,
    toolInput: [current.toolInput, next.toolInput].filter(Boolean).join("\n"),
    toolResult: [current.toolResult, next.toolResult].filter(Boolean).join("\n"),
  };
}

// Uploads selected files before the related chat round is persisted.
async function uploadDocuments(api, uploadUrl, files) {
  const form = new FormData();
  files.forEach((file) => form.append("file", file));
  const target = new URL(uploadUrl, api.client.baseUrl);
  const base = new URL(api.client.baseUrl);
  const response = target.origin === base.origin
    ? await api.client.send(`${target.pathname}${target.search}`, { method: "POST", body: form })
    : await fetch(uploadUrl, { method: "POST", body: form });
  if (!response.ok)
    throw new Error(`Document upload failed with status ${response.status}`);
}

async function generateChatName(api, model, userPrompt) {
  try {
    const stream = api.llm.userCall({
      path: "open-ai/open_router",
      model,
      systemPrompt: "You create short chat titles. Return only a title of 2 to 6 words. Never repeat the request verbatim. Do not include labels, quotes, explanations, or punctuation.",
      userPrompt: `Create a title for the user request between <request> and </request>.\n<request>\n${userPrompt}\n</request>`,
    });
    let title = "";
    for await (const chunk of stream) title += chunk?.text || "";
    const normalized = title
      .replace(/[\r\n]+/g, " ")
      .replace(/^(title|chat title)\s*:\s*/i, "")
      .replace(/^['"`]+|['"`]+$/g, "")
      .replace(/[.!?]+$/, "")
      .trim();
    return normalized ? normalized.slice(0, 80) : null;
  } catch {
    return null;
  }
}

async function persistChatName(api, userData, localData, lab, chat, name) {
  const updatedChat = {
    ...(await api.chats.update(userData.userId, lab.id, chat.id, {
    ...chat,
    name,
    })),
    naming: false,
  };
  return saveNamedChat(userData, localData, lab, updatedChat);
}

function finishChatNaming(userData, localData, lab, chat) {
  return saveNamedChat(userData, localData, lab, { ...chat, naming: false });
}

function saveNamedChat(userData, localData, lab, updatedChat) {
  const latestLab = userData.getLabs().find((candidate) => candidate.id === lab.id);
  const updatedLab = userData.replaceLabChats(
    lab.id,
    (latestLab?.chats || []).map((candidate) =>
      candidate.id === updatedChat.id ? updatedChat : candidate,
    ),
  );
  if (updatedLab) localData.setCurrentUserLab(updatedLab);
  localData.updateCurrentChat(updatedChat);
  return updatedChat;
}
