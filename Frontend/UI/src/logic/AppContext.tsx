import { harnness } from "./harnness";
import { reportedCost } from "./reportedCost";
import type { AppPayload, McpApp } from "@harnness/sdk-vite-jsx";
import { chatStore } from "./ChatContext";
import {
  createContext,
  type Dispatch,
  type ReactNode,
  type SetStateAction,
  useContext,
  useEffect,
  useState,
} from "react";
import { login } from "./authentication/login";
import { signin } from "./authentication/signin";
import { signup } from "./authentication/signup";
import { loadMultimediaFiles, saveMultimediaFiles } from "./multimediaFileStore";
import type {
  AuthCredentials,
  AuthSession,
  AuthTokens,
} from "./authentication/authentication.types";

const CURRENT_LAB_KEY = "harnness-current-lab";
const CURRENT_CHAT_KEY = "harnness-current-chat";
const CURRENT_MODEL_KEY = "harnness-current-model";
const CURRENT_MODEL_PATH_KEY = "harnness-current-model-path";
const CURRENT_REASONING_EFFORT_KEY = "harnness-current-reasoning-effort";
const chatNativeUsageKey = (chatId: number) => `harnness-chat-native-usage-${chatId}`;
let modelCatalog: Array<{ id?: string; name?: string; [key: string]: unknown }> | null = null;
let modelCatalogRequest: Promise<Array<{ id?: string; name?: string; [key: string]: unknown }>> | null = null;
let decisionModelCatalog: Array<{ id?: string; name?: string; [key: string]: unknown }> | null = null;
let decisionModelCatalogRequest: Promise<Array<{ id?: string; name?: string; [key: string]: unknown }>> | null = null;

const readStoredId = (key: string) => {
  const value = globalThis.localStorage?.getItem(key);
  return value ? Number(value) : null;
};

const appendResponseChunk = (current: string, next: string) => {
  if (!current || !next) return current + next;
  const needsSeparator = /[.!?]$/.test(current) && /^[\p{L}\p{N}]/u.test(next);
  return current + (needsSeparator ? " " : "") + next;
};

export interface WorkspaceItem {
  id: number;
  name?: string;
  [key: string]: unknown;
}

function appsOf(payload: AppPayload | string | null | undefined): McpApp[] {
  if (!payload || typeof payload === "string") return [];
  if (payload.mcp_apps?.length) return payload.mcp_apps;
  if (payload.mcpApps?.length) return payload.mcpApps;
  const app = payload.mcp_app ?? payload.mcpApp;
  return app ? [app] : [];
}

interface WorkspaceState {
  userId: number | null;
  labs: Map<number, WorkspaceItem>;
  current_lab: number | null;
  chats: Map<number, WorkspaceItem>;
  current_chat: number | null;
  isLoading: boolean;
}

interface AppState {
  count: number;
  setCount: Dispatch<SetStateAction<number>>;
  newChat: () => void;
  deleteChat: (chatId: number) => Promise<void>;
  updateChat: (chatId: number, changes: Record<string, unknown>) => Promise<WorkspaceItem>;
  chatUsage: (chatId: number) => Promise<Array<Record<string, unknown>>>;
  chatCalls: (chatId: number) => Promise<Array<Record<string, unknown>>>;
  currentModel: string;
  currentModelPath: string;
  setCurrentModel: (model: string, path?: string) => void;
  reasoningEffort: string | null;
  setReasoningEffort: (effort: string | null) => void;
  namingModel: string;
  loadModels: () => Promise<Array<{ id?: string; name?: string; [key: string]: unknown }>>;
  loadDecisionModels: () => Promise<Array<{ id?: string; name?: string; [key: string]: unknown }>>;
  sendMessage: () => Promise<unknown>;
  labSettings: {
    update: (labId: number, changes: Record<string, unknown>) => Promise<WorkspaceItem>;
    nativeTools: (labId: number) => Promise<Array<Record<string, unknown>>>;
    updateNativeToolParameter: (labId: number, toolId: number | string, parameterId: number | string, value: unknown) => Promise<unknown>;
     skills: {
      findAll: (labId: number) => Promise<Array<Record<string, unknown>>>;
      create: (labId: number, skill: Record<string, unknown>) => Promise<Record<string, unknown>>;
      update: (labId: number, skillId: number | string, skill: Record<string, unknown>) => Promise<Record<string, unknown>>;
       delete: (labId: number, skillId: number | string) => Promise<void>;
     };
      systemPrompts: {
       findAll: (labId: number) => Promise<Array<Record<string, unknown>>>;
       create: (labId: number, prompt: Record<string, unknown>) => Promise<Record<string, unknown>>;
       update: (labId: number, promptId: number | string, prompt: Record<string, unknown>) => Promise<Record<string, unknown>>;
       delete: (labId: number, promptId: number | string) => Promise<void>;
       setAvailable: (labId: number, promptId: number | string, available: boolean) => Promise<void>;
       findForChat: (labId: number, chatId: number) => Promise<Array<Record<string, unknown>>>;
        assignToChat: (labId: number, chatId: number, promptId: number | string) => Promise<void>;
      };
      paths: {
        findAll: (labId: number) => Promise<Array<Record<string, unknown>>>;
        create: (labId: number, path: Record<string, unknown>) => Promise<Record<string, unknown>>;
        update: (labId: number, pathId: number | string, path: Record<string, unknown>) => Promise<Record<string, unknown>>;
        delete: (labId: number, pathId: number | string) => Promise<void>;
      };
    mcps: {
      findAll: (labId: number) => Promise<Array<Record<string, unknown>>>;
      validate: (labId: number, mcp: Record<string, unknown>) => Promise<unknown>;
      create: (labId: number, mcp: Record<string, unknown>) => Promise<Record<string, unknown>>;
      delete: (labId: number, mcpId: number | string) => Promise<void>;
    };
  };
  providers: {
    saveKey: (providerName: string, apiKey: string) => Promise<void>;
    keyStatus: (providerName: string) => Promise<{ provider: string; configured: boolean }>;
    chatGptLogin: () => Promise<{ authorizationUrl: string }>;
    chatGptStatus: () => Promise<{ connected: boolean; email?: string }>;
    chatGptLogout: () => Promise<{ remoteRevocationConfirmed: boolean }>;
  };
  authentication: {
    session: AuthSession | null;
    isAuthenticated: boolean;
    login: (credentials: AuthCredentials) => Promise<AuthSession>;
    signin: (credentials: AuthCredentials) => Promise<AuthSession>;
    signup: (credentials: AuthCredentials) => Promise<AuthSession>;
    logout: () => void;
  };
  workspace: WorkspaceState & {
    createLab: (name: string, description?: string) => Promise<WorkspaceItem>;
    setCurrentLab: (labId: number | null) => Promise<void>;
    setCurrentChat: (chatId: number | null) => Promise<void>;
    reload: () => Promise<void>;
  };
}

const AppContext = createContext<AppState | null>(null);

export function AppProvider({children}:{children : ReactNode}){
  const [count, setCount] = useState(0);
  const [currentModel, setCurrentModel] = useState(() => globalThis.localStorage?.getItem(CURRENT_MODEL_KEY) || "");
  const [currentModelPath, setCurrentModelPath] = useState(() => globalThis.localStorage?.getItem(CURRENT_MODEL_PATH_KEY) || "open-ai/open_router");
  const [reasoningEffort, setReasoningEffortState] = useState<string | null>(() => {
    const value = globalThis.localStorage?.getItem(CURRENT_REASONING_EFFORT_KEY);
    return value || null;
  });
  const [namingModel, setNamingModel] = useState("");
  const [session, setSession] = useState<AuthSession | null>(() => {
    const accessToken = harnness.client.getAccessToken();
    const refreshToken = harnness.client.getRefreshToken();

    if (!accessToken || !refreshToken) return null;

    return {
      tokenType: "Bearer",
      accessToken,
      refreshToken,
      expiresIn: 0,
      identity: harnness.auth.getIdentity(),
    };
  });
  const [workspace, setWorkspace] = useState<WorkspaceState>({
    userId: null,
    labs: new Map(),
    current_lab: null,
    chats: new Map(),
    current_chat: null,
    isLoading: false,
  });

  useEffect(() => {
    const savedTheme = globalThis.localStorage?.getItem("harnness-theme");
    document.documentElement.classList.toggle("dark", savedTheme === "dark");
  }, []);

  useEffect(() => {
    const refreshModelCatalog = () => { modelCatalog = null; };
    globalThis.addEventListener?.("harnness-providers-changed", refreshModelCatalog);
    return () => globalThis.removeEventListener?.("harnness-providers-changed", refreshModelCatalog);
  }, []);

  // Persists the shared multimedia list whenever a component changes it.
  const updateMultimediaFiles = (
    nextFiles: File[] | ((current: File[]) => File[]),
  ) => {
    const currentFiles = chatStore.get().multimediaFiles;
    const next = typeof nextFiles === "function" ? nextFiles(currentFiles) : nextFiles;
    chatStore.set({ multimediaFiles: next });
    void saveMultimediaFiles(next);
  };

  const setPersistedCurrentModel = (model: string, path = currentModelPath) => {
    setCurrentModel(model);
    setCurrentModelPath(path);
    if (model) globalThis.localStorage?.setItem(CURRENT_MODEL_KEY, model);
    else globalThis.localStorage?.removeItem(CURRENT_MODEL_KEY);
    if (path) globalThis.localStorage?.setItem(CURRENT_MODEL_PATH_KEY, path);
    else globalThis.localStorage?.removeItem(CURRENT_MODEL_PATH_KEY);
  };

  const setReasoningEffort = (effort: string | null) => {
    setReasoningEffortState(effort);
    if (effort) globalThis.localStorage?.setItem(CURRENT_REASONING_EFFORT_KEY, effort);
    else globalThis.localStorage?.removeItem(CURRENT_REASONING_EFFORT_KEY);
  };

  const sendMessage = async () => {
    const chatState = chatStore.get();
    if (chatState.isResponding) return;
    if (!workspace.userId || workspace.current_lab === null) {
      throw new Error("A user and current lab are required to send a message.");
    }
    const userId = workspace.userId;
    const labId = workspace.current_lab;
    if (!chatState.messageText.trim()) {
      throw new Error("Message text cannot be empty.");
    }

    const submittedMessage = chatState.messageText;
    const submittedFiles = chatState.multimediaFiles;
    // Hide the draft while title generation and the request are in flight.
    chatStore.set({ messageText: "" });
    updateMultimediaFiles([]);
    let selectedChatModel = currentModel || "openai/gpt-4o";
    let selectedPath = currentModelPath;
    if (selectedPath === "chatgpt/openai") {
      const chatGptModels = (await loadModels()).filter((model) => model.provider === "chatgpt/openai");
      if (!chatGptModels.some((model) => (model.id || model.name) === selectedChatModel)) {
        const firstChatGptModel = chatGptModels[0]?.id || chatGptModels[0]?.name;
        if (firstChatGptModel) {
          selectedChatModel = firstChatGptModel;
          setPersistedCurrentModel(firstChatGptModel, "chatgpt/openai");
        }
      }
    }
    const messageBlockId = `${Date.now()}`;
    chatStore.set({ isResponding: true, currentChat: [
      ...chatState.currentChat,
      { id: messageBlockId, question: submittedMessage, response: "" },
    ] });

    let chatId = workspace.current_chat;
    try {
       if (chatId === null && chatState.currentChat.length === 0) {
         let generatedName = "New chat";
         const titleStream = (harnness as any).llm.userCall({
           path: selectedPath,
           model: selectedChatModel,
            systemPrompt: "You are naming a chat. The text below is the user's request. Create a short title for that user request. Do not answer the question or fulfill the request. Return only 2 to 6 words with no quotes or punctuation.",
            userPrompt: `This is the user's request:\n<user_request>\n${submittedMessage}\n</user_request>\nCreate a title for it only.`,
         });
         let title = "";
         for await (const chunk of titleStream) title += chunk.text || "";
         if (title.trim()) generatedName = title.replace(/["'`.!?]/g, "").trim().slice(0, 80);

        const createdChat = await harnness.chats.create(
           userId,
           labId,
          { name: generatedName },
        );
        chatId = createdChat.id;
        localStorage.setItem(CURRENT_CHAT_KEY, String(chatId));
        setWorkspace((current) => ({
          ...current,
          current_chat: chatId,
          chats: new Map(current.chats).set(createdChat.id, createdChat),
        }));
      }

      const lab = workspace.labs.get(workspace.current_lab);
        const request = {
          path: selectedPath,
        model: selectedChatModel,
        userPrompt: submittedMessage,
        ...(selectedChatModel.toLowerCase().includes("lyria")
          ? { outputModalities: ["text", "audio"] }
          : {}),
          profile: lab?.name || "default",
          ...(reasoningEffort ? { options: { reasoningEffort } } : {}),
         ...(chatId === null ? {} : { chatId, filters: ["full-chat"] }),
       };
       const uploadedAttachments = chatState.multimediaFiles.length > 0
         ? await Promise.all(chatState.multimediaFiles.map((file) => harnness.files.upload(
           userId,
           labId,
          file,
        ))).then((storedFiles) => storedFiles.map((stored, index) => {
          const saved = stored as { name?: string; downloaderUrl?: string };
          return {
             reference: saved.name || chatState.multimediaFiles[index].name,
            path: saved.downloaderUrl || "",
            uploaded: true,
            document: false,
          };
        }))
        : [];
       const requestWithMedia = uploadedAttachments.length > 0
         ? { ...request, inputMediaUrls: uploadedAttachments.map((attachment) => attachment.path).filter(Boolean) }
         : request;
       const stream = harnness.llm.userCall(requestWithMedia);
       console.log("Harnness stream started");
      let answer = "";
      let apps: McpApp[] = [];
      let responseMedia: Array<{ mediaType?: string; url?: string; data?: string; name?: string }> = [];
      let inputTokens = 0;
      let outputTokens = 0;
       let cost: number | null = null;
       let lastUiUpdate = 0;
       for await (const chunk of stream) {
        const incoming = appsOf(chunk);
        if (incoming.length) apps = [...apps, ...incoming];
        const metadata = chunk as { cost?: number; native_tokens?: unknown };
        cost = metadata.cost ?? reportedCost(metadata.native_tokens) ?? cost;
        answer = appendResponseChunk(answer, chunk.text || "");
        const media = (chunk as { media?: Array<{ mediaType?: string; url?: string; data?: string; name?: string }> }).media || [];
        if (media.length > 0) responseMedia = [...responseMedia, ...media];
        const usageChunk = chunk as { input_tokens?: number; output_tokens?: number };
        inputTokens = Math.max(inputTokens, Number(usageChunk.input_tokens || 0));
        outputTokens = Math.max(outputTokens, Number(usageChunk.output_tokens || 0));
         const now = performance.now();
         if (now - lastUiUpdate >= 50) {
           lastUiUpdate = now;
            const update = { response: answer, media: responseMedia, apps };
            chatStore.set((current) => ({ ...current, currentChat: current.currentChat.map((block) => (
              block.id === messageBlockId ? { ...block, ...update } : block
            )) }));
         }
       }
        chatStore.set((current) => ({ ...current, currentChat: current.currentChat.map((block) => (
          block.id === messageBlockId ? { ...block, response: answer, media: responseMedia, apps } : block
        )) }));
       if (chatId !== null) {
        await harnness.chats.addRound(workspace.userId, workspace.current_lab, chatId, {
          reportedCost: cost,
          questionContent: submittedMessage,
          responseContent: answer,
          model: selectedChatModel,
           inputTokens,
           outputTokens,
           attachments: uploadedAttachments,
           media: responseMedia,
           mcp_apps: apps,
       });
         const completedChatId = chatId;
         setWorkspace((current) => {
           const chat = current.chats.get(completedChatId);
           if (!chat) return current;
           return {
             ...current,
             chats: new Map(current.chats).set(completedChatId, {
               ...chat,
               lastActivityDate: new Date().toISOString(),
               lastQuestion: submittedMessage,
             }),
           };
         });
       }
      console.log("Harnness stream completed:", answer);
      return answer;
    } catch (error) {
      const errorMessage = error instanceof Error ? error.message : "Unable to complete this message.";
      if (!chatStore.get().messageText && chatStore.get().multimediaFiles.length === 0) {
        chatStore.set({ messageText: submittedMessage, multimediaFiles: submittedFiles });
        void saveMultimediaFiles(submittedFiles);
      }
      chatStore.set((current) => ({ ...current, currentChat: current.currentChat.map((block) => (
        block.id === messageBlockId
          ? { ...block, response: `Unable to complete this message.\n\n${errorMessage}` }
          : block
      )) }));
      throw error;
    } finally {
      chatStore.set({ isResponding: false });
    }
  };

  const newChat = () => {
    setWorkspace((current) => ({ ...current, current_chat: null }));
    chatStore.set({ currentChat: [], messageText: "" });
    localStorage.removeItem(CURRENT_CHAT_KEY);
  };

  const deleteChat = async (chatId: number) => {
    if (workspace.userId === null || workspace.current_lab === null) return;
    await harnness.chats.delete(workspace.userId, workspace.current_lab, chatId);
    setWorkspace((current) => {
      const chats = new Map(current.chats);
      chats.delete(chatId);
      return {
        ...current,
        chats,
        current_chat: current.current_chat === chatId ? null : current.current_chat,
      };
    });
    if (workspace.current_chat === chatId) chatStore.set({ currentChat: [] });
    if (workspace.current_chat === chatId) localStorage.removeItem(CURRENT_CHAT_KEY);
  };

  const updateChat = async (chatId: number, changes: Record<string, unknown>) => {
    if (workspace.userId === null || workspace.current_lab === null) throw new Error("A user and current lab are required.");
    const updated = await (harnness as any).chats.update(workspace.userId, workspace.current_lab, chatId, changes);
    setWorkspace((current) => ({
      ...current,
      chats: new Map(current.chats).set(updated.id, updated),
    }));
    return updated;
  };

  const chatUsage = async (chatId: number) => {
    if (workspace.userId === null || workspace.current_lab === null) throw new Error("A user and current lab are required.");
    return await (harnness as any).chats.usage(workspace.userId, workspace.current_lab, chatId) as Array<Record<string, unknown>>;
  };

  const chatCalls = async (chatId: number) => {
    if (workspace.userId === null || workspace.current_lab === null) throw new Error("A user and current lab are required.");
    const history = await harnness.chats.getHistory(workspace.userId, workspace.current_lab, chatId);
    let cachedNativeUsage: unknown[] = [];
    try {
      const saved = JSON.parse(localStorage.getItem(chatNativeUsageKey(chatId)) || "[]");
      cachedNativeUsage = Array.isArray(saved) ? saved : [saved];
    } catch { cachedNativeUsage = []; }
    return history.map((item: any, index: number) => ({
      response: {
        inputTokens: item.question?.inputTokens || 0,
        outputTokens: item.response?.outputTokens || 0,
        reportedCost: item.response?.reportedCost ?? reportedCost(
          item.response?.native_tokens ?? item.response?.nativeTokens ?? cachedNativeUsage[index]),
      },
    }));
  };

  // Restores multimedia files from IndexedDB when the application starts or refreshes.
  useEffect(() => {
    void loadMultimediaFiles().then((files) => chatStore.set({ multimediaFiles: files })).catch(() => undefined);
  }, []);

  const loadChatHistory = async (userId: number, labId: number, chatId: number) => {
    const history = await harnness.chats.getHistory(userId, labId, chatId);
    const contentOf = (value: { content?: string } | string | null | undefined) =>
      typeof value === "string" ? value : value?.content || "";
    const mediaOf = (value: { content?: string; media?: Array<{ mediaType?: string; url?: string; data?: string; name?: string }> } | string | null | undefined) => typeof value === "string" ? [] : value?.media || [];
    const markdownMediaOf = (content: string) => Array.from(content.matchAll(/!\[([^\]]*)\]\(([^)]+)\)/g)).map((match) => ({ mediaType: "image/*", url: match[2], name: match[1] || "Generated image" }));

    chatStore.set({ currentChat: history.map((item, index) => ({
        id: `${chatId}-${index}`,
        question: contentOf(item.question),
        response: contentOf(item.response),
        apps: appsOf(item.response),
        media: mediaOf(item.response).length > 0 ? mediaOf(item.response) : markdownMediaOf(contentOf(item.response)),
      })) });
  };

  const loadChats = async (userId: number, labId: number | null) => {
    if (labId === null) {
      setWorkspace((current) => ({
        ...current,
        chats: new Map(),
        current_chat: null,
        isLoading: false,
      }));
      return [];
    }

    const chats = await harnness.chats.findAll(userId, labId);
    setWorkspace((current) => ({
      ...current,
      chats: new Map(chats.map((chat) => [chat.id, chat])),
      current_chat: null,
      isLoading: false,
    }));
    return chats;
  };

  const loadWorkspace = async (userId: number | null) => {
    if (userId === null) {
      setWorkspace({
        userId: null,
        labs: new Map(),
        current_lab: null,
        chats: new Map(),
        current_chat: null,
        isLoading: false,
      });
      return;
    }

    setWorkspace((current) => ({ ...current, userId, isLoading: true }));
    const labs = await harnness.profileSettings.findAll(userId);
    const labsById = new Map(labs.map((lab) => [lab.id, lab]));
    const defaultLab = labs.find((lab) => lab.name?.toLowerCase() === "default");
    const storedLab = readStoredId(CURRENT_LAB_KEY);
    const currentLab = storedLab !== null && labsById.has(storedLab)
      ? storedLab
      : defaultLab?.id ?? null;

    setWorkspace((current) => ({
      ...current,
      userId,
      labs: labsById,
      current_lab: currentLab,
    }));
    const selectedLab = currentLab === null ? undefined : labsById.get(currentLab);
    setNamingModel(String(selectedLab?.chatNameNominator || ""));
    const chats = await loadChats(userId, currentLab);
    const storedChat = readStoredId(CURRENT_CHAT_KEY);
    if (currentLab !== null && storedChat !== null && chats.some((chat) => chat.id === storedChat)) {
      localStorage.setItem(CURRENT_LAB_KEY, String(currentLab));
      localStorage.setItem(CURRENT_CHAT_KEY, String(storedChat));
      setWorkspace((current) => ({ ...current, current_chat: storedChat }));
      await loadChatHistory(userId, currentLab, storedChat);
    }
  };

  const setCurrentLab = async (labId: number | null) => {
    if (labId !== null && !workspace.labs.has(labId)) return;
    if (workspace.userId === null) return;

    chatStore.set({ currentChat: [] });
    if (labId === null) localStorage.removeItem(CURRENT_LAB_KEY);
    else localStorage.setItem(CURRENT_LAB_KEY, String(labId));
    localStorage.removeItem(CURRENT_CHAT_KEY);
    setWorkspace((current) => ({
      ...current,
      current_lab: labId,
      chats: new Map(),
      current_chat: null,
      isLoading: true,
    }));
    const selectedLab = labId === null ? undefined : workspace.labs.get(labId);
    setNamingModel(String(selectedLab?.chatNameNominator || ""));
    await loadChats(workspace.userId, labId);
  };

  const createLab = async (name: string, description = "") => {
    if (workspace.userId === null) throw new Error("You must be signed in to create a lab.");
    const lab = await (harnness as any).profileSettings.create(workspace.userId, { name: name.trim(), description: description.trim() || null });
    setWorkspace((current) => ({ ...current, labs: new Map(current.labs).set(lab.id, lab) }));
    return lab;
  };

  const loadModels = () => {
    if (!modelCatalogRequest) {
      modelCatalogRequest = Promise.allSettled([
        harnness.llm.listModels({ path: "open-ai/open_router" }),
        harnness.llm.listModels({ path: "chatgpt/openai" }),
      ]).then((results) => {
        const paths = ["open-ai/open_router", "chatgpt/openai"];
        const models = results.flatMap((result, index) => result.status === "fulfilled"
          ? result.value.map((model) => ({ ...model, provider: paths[index] }))
          : []);
        modelCatalog = models;
        return models;
      }).finally(() => { modelCatalogRequest = null; });
    }
    return modelCatalogRequest;
  };

  const loadDecisionModels = () => {
    if (decisionModelCatalog) return Promise.resolve(decisionModelCatalog);
    if (!decisionModelCatalogRequest) {
      decisionModelCatalogRequest = (harnness as any).decisions.listModels({ path: "open-ai/open_router" }).then((models: Array<{ id?: string; name?: string; [key: string]: unknown }>) => {
        decisionModelCatalog = models;
        return models;
      }).finally(() => { decisionModelCatalogRequest = null; });
    }
    return decisionModelCatalogRequest!;
  };

  // Warm both catalogs while the authenticated workspace is loading, rather than when a picker opens.
  useEffect(() => {
    if (session?.identity?.id) {
      void loadModels();
    }
  }, [session?.identity?.id]);

  const updateLab = async (labId: number, changes: Record<string, unknown>) => {
    if (workspace.userId === null) throw new Error("You must be signed in to update a lab.");
    const existing = workspace.labs.get(labId);
    const payload = {
      name: existing?.name || "default",
      description: existing?.description ?? null,
      documents_url_uploader: existing?.documentsUrlUploader ?? null,
      documents_url_downloader: existing?.documentsUrlDownloader ?? null,
      chat_name_nominator: existing?.chatNameNominator ?? null,
      default_context_decision_pruning: existing?.defaultContextDecisionPruning ?? false,
      default_tool_decision_pruning: existing?.defaultToolDecisionPruning ?? false,
      default_skill_decision_pruning: existing?.defaultSkillDecisionPruning ?? false,
      default_context_decision_model: existing?.defaultContextDecisionModel ?? "typesafe/jev-1.14",
      default_tool_decision_model: existing?.defaultToolDecisionModel ?? "typesafe/jev-1.14",
      default_decision_threshold: existing?.defaultDecisionThreshold ?? 0.5,
      default_skill_decision_model: existing?.defaultSkillDecisionModel ?? "typesafe/jev-1.14",
      ...changes,
    };
    const updated = await (harnness as any).profileSettings.update(workspace.userId, labId, payload);
    setWorkspace((current) => {
      const labs = new Map(current.labs);
      labs.set(updated.id, updated);
      return { ...current, labs };
    });
    return updated;
  };

  const labSettings = {
    update: updateLab,
    nativeTools: (labId: number) => {
      if (workspace.userId === null) return Promise.reject(new Error("You must be signed in."));
      return (harnness as any).nativeTools.findAll(workspace.userId, labId);
    },
    updateNativeToolParameter: (labId: number, toolId: number | string, parameterId: number | string, value: unknown) => {
      if (workspace.userId === null) return Promise.reject(new Error("You must be signed in."));
      return (harnness as any).nativeTools.updateParameter(workspace.userId, labId, toolId, parameterId, value);
    },
     skills: {
      findAll: (labId: number) => workspace.userId === null
        ? Promise.reject(new Error("You must be signed in."))
        : (harnness as any).skills.findAll(workspace.userId, labId),
      create: (labId: number, skill: Record<string, unknown>) => workspace.userId === null
        ? Promise.reject(new Error("You must be signed in."))
        : (harnness as any).skills.create(workspace.userId, labId, skill),
      update: (labId: number, skillId: number | string, skill: Record<string, unknown>) => workspace.userId === null
        ? Promise.reject(new Error("You must be signed in."))
        : (harnness as any).skills.update(workspace.userId, labId, skillId, skill),
       delete: (labId: number, skillId: number | string) => workspace.userId === null
         ? Promise.reject(new Error("You must be signed in."))
         : (harnness as any).skills.delete(workspace.userId, labId, skillId),
     },
      systemPrompts: {
       findAll: (labId: number) => workspace.userId === null
         ? Promise.reject(new Error("You must be signed in."))
         : harnness.systemPrompts.findAll(workspace.userId, labId),
       create: (labId: number, prompt: Record<string, unknown>) => workspace.userId === null
         ? Promise.reject(new Error("You must be signed in."))
         : harnness.systemPrompts.create(workspace.userId, labId, prompt),
       update: (labId: number, promptId: number | string, prompt: Record<string, unknown>) => workspace.userId === null
         ? Promise.reject(new Error("You must be signed in."))
         : harnness.systemPrompts.update(workspace.userId, labId, promptId, prompt),
       delete: (labId: number, promptId: number | string) => workspace.userId === null
         ? Promise.reject(new Error("You must be signed in."))
         : harnness.systemPrompts.delete(workspace.userId, labId, promptId),
       setAvailable: (labId: number, promptId: number | string, available: boolean) => workspace.userId === null
         ? Promise.reject(new Error("You must be signed in."))
         : harnness.systemPrompts.setAvailable(workspace.userId, labId, promptId, available),
       findForChat: (labId: number, chatId: number) => workspace.userId === null
         ? Promise.reject(new Error("You must be signed in."))
         : harnness.systemPrompts.findForChat(workspace.userId, labId, chatId),
        assignToChat: (labId: number, chatId: number, promptId: number | string) => workspace.userId === null
          ? Promise.reject(new Error("You must be signed in."))
          : harnness.systemPrompts.assignToChat(workspace.userId, labId, chatId, promptId),
      },
      paths: {
        findAll: (labId: number) => workspace.userId === null
          ? Promise.reject(new Error("You must be signed in."))
          : harnness.labPaths.findAll(workspace.userId, labId),
        create: (labId: number, path: Record<string, unknown>) => workspace.userId === null
          ? Promise.reject(new Error("You must be signed in."))
          : harnness.labPaths.create(workspace.userId, labId, path),
        update: (labId: number, pathId: number | string, path: Record<string, unknown>) => workspace.userId === null
          ? Promise.reject(new Error("You must be signed in."))
          : harnness.labPaths.update(workspace.userId, labId, pathId, path),
        delete: (labId: number, pathId: number | string) => workspace.userId === null
          ? Promise.reject(new Error("You must be signed in."))
          : harnness.labPaths.delete(workspace.userId, labId, pathId),
      },
    mcps: {
      findAll: (labId: number) => workspace.userId === null
        ? Promise.reject(new Error("You must be signed in."))
        : (harnness as any).profileMcps.findAll(workspace.userId, labId),
      create: (labId: number, mcp: Record<string, unknown>) => workspace.userId === null
        ? Promise.reject(new Error("You must be signed in."))
        : (harnness as any).profileMcps.create(workspace.userId, labId, mcp),
      validate: (labId: number, mcp: Record<string, unknown>) => workspace.userId === null
        ? Promise.reject(new Error("You must be signed in."))
        : (harnness as any).profileMcps.validate(workspace.userId, labId, mcp),
      delete: (labId: number, mcpId: number | string) => workspace.userId === null
        ? Promise.reject(new Error("You must be signed in."))
        : (harnness as any).profileMcps.delete(workspace.userId, labId, mcpId),
    },
  };

  const providers = {
    saveKey: async (providerName: string, apiKey: string) => {
      if (workspace.userId === null) throw new Error("You must be signed in.");
      await (harnness as any).llmProviders.saveKey(workspace.userId, providerName, apiKey);
    },
    keyStatus: async (providerName: string) => {
      if (workspace.userId === null) throw new Error("You must be signed in.");
      return (harnness as any).llmProviders.keyStatus(workspace.userId, providerName);
    },
    chatGptLogin: async () => {
      if (workspace.userId === null) throw new Error("You must be signed in.");
      return (harnness as any).llmProviders.chatGptLogin();
    },
    chatGptStatus: async () => {
      if (workspace.userId === null) throw new Error("You must be signed in.");
      return (harnness as any).llmProviders.chatGptStatus();
    },
    chatGptLogout: async () => {
      if (workspace.userId === null) throw new Error("You must be signed in.");
      return (harnness as any).llmProviders.chatGptLogout();
    },
  };

  // Selects a chat only when it belongs to the currently loaded chat map.
  const setCurrentChat = async (chatId: number | null) => {
    if (chatId !== null && !workspace.chats.has(chatId)) return;
    setWorkspace((current) => ({ ...current, current_chat: chatId }));
    if (chatId === null) localStorage.removeItem(CURRENT_CHAT_KEY);
    else localStorage.setItem(CURRENT_CHAT_KEY, String(chatId));

    if (chatId === null || workspace.userId === null || workspace.current_lab === null) {
      chatStore.set({ currentChat: [] });
      return;
    }

    await loadChatHistory(workspace.userId, workspace.current_lab, chatId);
  };

  // Loads the authenticated user's labs and chats when authentication becomes available.
  useEffect(() => {
    if (
      session?.identity?.id &&
      (workspace.userId !== session.identity.id || workspace.labs.size === 0)
    ) {
      void loadWorkspace(session.identity.id);
    }
  }, [session?.identity?.id]);

  // Combines SDK tokens with the decoded authenticated identity.
  const createSession = (tokens: AuthTokens): AuthSession => ({
    ...tokens,
    identity: harnness.auth.getIdentity(),
  });

  const authenticate = async (
    authenticateUser: (credentials: AuthCredentials) => Promise<AuthTokens>,
    credentials: AuthCredentials,
  ) => {
    const tokens = await authenticateUser(credentials);
    const nextSession = createSession(tokens);
    setSession(nextSession);
    await loadWorkspace(nextSession.identity?.id ?? null);
    return nextSession;
  };

  const authentication = {
    session,
    isAuthenticated: session !== null,
    login: (credentials: AuthCredentials) =>
      authenticate((value) => login(harnness.client, value), credentials),
    signin: (credentials: AuthCredentials) =>
      authenticate((value) => signin(harnness.client, value), credentials),
    signup: (credentials: AuthCredentials) =>
      authenticate((value) => signup(harnness.client, value), credentials),
    logout: () => {
      harnness.auth.logout();
      setSession(null);
      void loadWorkspace(null);
    },
  };

  return (
    <AppContext.Provider
      value={{
        count,
        setCount,
         newChat,
        deleteChat,
        updateChat,
        chatUsage,
        chatCalls,
         currentModel,
        currentModelPath,
        reasoningEffort,
        setReasoningEffort,
         setCurrentModel: setPersistedCurrentModel,
        namingModel,
        loadModels,
        loadDecisionModels,
        sendMessage,
        labSettings,
        providers,
        authentication,
        workspace: {
          ...workspace,
          createLab,
          setCurrentLab,
          setCurrentChat,
          reload: () => loadWorkspace(workspace.userId),
        },
      }}
    >
      {children}
    </AppContext.Provider>
  );
}

export function useApp(){
    const context = useContext(AppContext);

  if (!context) throw new Error("App provider is missing");

  return context;
}
