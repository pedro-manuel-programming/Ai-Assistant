declare module "@harnness/sdk-vite-jsx" {
  export interface UserNotification {
    notificationId: number;
    message: string;
    progress?: boolean;
    progressPercent?: number;
    options?: Array<string | { label: string; url?: string; solution?: string }>;
  }

  export interface McpApp {
    user: string;
    labId: number;
    mcpName: string;
    toolName: string;
    resourceUri: string;
    content: string;
    toolInput?: string | null;
    toolResult?: string | null;
  }

  export interface AppPayload {
    native_tokens?: unknown;
    mcp_apps?: McpApp[];
    mcpApps?: McpApp[];
    mcp_app?: McpApp | null;
    mcpApp?: McpApp | null;
  }

  export interface HarnnessClient {
    get(path: string, params?: Record<string, unknown>): Promise<unknown>;
    post(path: string, body?: unknown): Promise<unknown>;
    put(path: string, body?: unknown): Promise<unknown>;
    delete(path: string, params?: Record<string, unknown>): Promise<unknown>;
    authenticate(path: string, body: unknown): Promise<unknown>;
    getAccessToken(): string | null;
    getRefreshToken(): string | null;
  }

  export function createHarnnessClient(options?: {
    baseUrl?: string;
  }): {
    client: HarnnessClient;
    users: {
      subscribeToNotifications(userId: number, handlers: {
        onMessage: (event: UserNotification) => void;
        onError: (error: unknown) => void;
      }): () => void;
      solveNotification(userId: number, notificationId: number, solution: string): Promise<unknown>;
    };
    auth: {
      getIdentity(): { id: number; email?: string } | null;
      logout(): void;
    };
    profileSettings: {
      findAll(userId: number): Promise<Array<{ id: number; name?: string; [key: string]: unknown }>>;
    };
    chats: {
      create(userId: number, profileSettingsId: number, chat: { name: string }): Promise<{ id: number; name?: string; [key: string]: unknown }>;
      findAll(userId: number, profileSettingsId: number): Promise<Array<{ id: number; name?: string; [key: string]: unknown }>>;
      addRound(userId: number, profileSettingsId: number, chatId: number, round: Record<string, unknown>): Promise<unknown>;
      delete(userId: number, profileSettingsId: number, chatId: number): Promise<void>;
      getHistory(userId: number, profileSettingsId: number, chatId: number): Promise<Array<{
        question?: { content?: string } | string | null;
        response?: ({ content?: string } & AppPayload) | string | null;
      }>>;
    };
    systemPrompts: {
      create(userId: number, labId: number, prompt: Record<string, unknown>): Promise<Record<string, unknown>>;
      update(userId: number, labId: number, promptId: number | string, prompt: Record<string, unknown>): Promise<Record<string, unknown>>;
      delete(userId: number, labId: number, promptId: number | string): Promise<void>;
      findAll(userId: number, labId: number): Promise<Array<Record<string, unknown>>>;
      setAvailable(userId: number, labId: number, promptId: number | string, available: boolean): Promise<void>;
      findForChat(userId: number, labId: number, chatId: number): Promise<Array<Record<string, unknown>>>;
      assignToChat(userId: number, labId: number, chatId: number, promptId: number | string): Promise<void>;
    };
    files: {
      upload(userId: number, labId: number, file: File): Promise<unknown>;
    };
    llm: {
      listModels(params: { path: string }): Promise<Array<{ id?: string; name?: string; provider?: string; [key: string]: unknown }>>;
      userCall(params: Record<string, unknown>): AsyncIterable<{ text?: string } & AppPayload>;
      userCallMultipart(
        params: Record<string, unknown>,
        files: File[],
      ): AsyncIterable<{ text?: string } & AppPayload>;
    };
  };
}
