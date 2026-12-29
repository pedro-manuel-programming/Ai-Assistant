import { SystemPromptDto } from "./SystemPromptDto.js";

const base = (userId, labId) => `/users/${userId}/profile-settings/${labId}`;

export const createSystemPromptController = client => ({
  create: async (userId, labId, prompt) => new SystemPromptDto(await client.post(`${base(userId, labId)}/system-prompts`, prompt)),
  findAll: async (userId, labId) => (await client.get(`${base(userId, labId)}/system-prompts`)).map(prompt => new SystemPromptDto(prompt)),
  setAvailable: (userId, labId, promptId, available) => client.put(`${base(userId, labId)}/system-prompts/${promptId}/availability`, { available }),
  update: async (userId, labId, promptId, prompt) => new SystemPromptDto(await client.put(`${base(userId, labId)}/system-prompts/${promptId}`, prompt)),
  delete: (userId, labId, promptId) => client.delete(`${base(userId, labId)}/system-prompts/${promptId}`),
  findForChat: async (userId, labId, chatId) => (await client.get(`${base(userId, labId)}/chats/${chatId}/system-prompts`)).map(prompt => new SystemPromptDto(prompt)),
  assignToChat: (userId, labId, chatId, promptId) => client.put(`${base(userId, labId)}/chats/${chatId}/system-prompts/${promptId}`),
});
