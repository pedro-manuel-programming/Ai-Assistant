import { createHarnnessClient } from "@harnness/sdk-vite-jsx";

const client = createHarnnessClient({
  baseUrl: import.meta.env.VITE_API_URL || "http://localhost:8081",
});

// Keep provider settings available even when the installed SDK bundle predates the provider controller.
export const harnness = Object.assign(client, {
  llmProviders: {
    saveKey: (userId: number, providerName: string, apiKey: string) => client.client.post(
      `/users/${userId}/llm-providers/${encodeURIComponent(providerName)}/key`,
      { apiKey },
    ),
    keyStatus: (userId: number, providerName: string) => client.client.get(
      `/users/${userId}/llm-providers/${encodeURIComponent(providerName)}/status`, {},
    ) as Promise<{ provider: string; configured: boolean }>,
    chatGptLogin: () => client.client.post("/llm/chatgpt/login"),
    chatGptStatus: () => client.client.get("/llm/chatgpt/status", {}),
    chatGptLogout: () => client.client.delete("/llm/chatgpt/session"),
  },
  // Keep system prompts available when the installed SDK bundle predates this controller.
  systemPrompts: {
    create: async (userId: number, labId: number, prompt: Record<string, unknown>) => client.client.post(
      `/users/${userId}/profile-settings/${labId}/system-prompts`, prompt,
    ) as Promise<Record<string, unknown>>,
    update: async (userId: number, labId: number, promptId: number | string, prompt: Record<string, unknown>) => client.client.put(
      `/users/${userId}/profile-settings/${labId}/system-prompts/${promptId}`, prompt,
    ) as Promise<Record<string, unknown>>,
    delete: (userId: number, labId: number, promptId: number | string) => client.client.delete(
      `/users/${userId}/profile-settings/${labId}/system-prompts/${promptId}`,
    ) as Promise<void>,
    findAll: async (userId: number, labId: number) => client.client.get(
      `/users/${userId}/profile-settings/${labId}/system-prompts`,
    ) as Promise<Array<Record<string, unknown>>>,
    setAvailable: (userId: number, labId: number, promptId: number | string, available: boolean) => client.client.put(
      `/users/${userId}/profile-settings/${labId}/system-prompts/${promptId}/availability`, { available },
    ) as Promise<void>,
    findForChat: async (userId: number, labId: number, chatId: number) => client.client.get(
      `/users/${userId}/profile-settings/${labId}/chats/${chatId}/system-prompts`,
    ) as Promise<Array<Record<string, unknown>>>,
    assignToChat: (userId: number, labId: number, chatId: number, promptId: number | string) => client.client.put(
      `/users/${userId}/profile-settings/${labId}/chats/${chatId}/system-prompts/${promptId}`,
    ) as Promise<void>,
  },
  labPaths: {
    findAll: async (userId: number, labId: number) => client.client.get(
      `/users/${userId}/profile-settings/${labId}/paths`,
    ) as Promise<Array<Record<string, unknown>>>,
    create: async (userId: number, labId: number, path: Record<string, unknown>) => client.client.post(
      `/users/${userId}/profile-settings/${labId}/paths`, path,
    ) as Promise<Record<string, unknown>>,
    update: async (userId: number, labId: number, pathId: number | string, path: Record<string, unknown>) => client.client.put(
      `/users/${userId}/profile-settings/${labId}/paths/${pathId}`, path,
    ) as Promise<Record<string, unknown>>,
    delete: (userId: number, labId: number, pathId: number | string) => client.client.delete(
      `/users/${userId}/profile-settings/${labId}/paths/${pathId}`,
    ) as Promise<void>,
  },
});
