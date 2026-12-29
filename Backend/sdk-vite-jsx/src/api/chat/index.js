import { ChatDto } from "./ChatDto.js";
import { ChatHistoryDto } from "./ChatHistoryDto.js";

export const createChatController = client => ({
  fullChat: dto => client.post(`/users/${dto.userId}/profile-settings/${dto.profileSettingsId}/chats/full`, dto),
  create: async (userId, profileSettingsId, chat) => new ChatDto(await client.post(`/users/${userId}/profile-settings/${profileSettingsId}/chats`, chat)),
  findAll: async (userId, profileSettingsId) => (await client.get(`/users/${userId}/profile-settings/${profileSettingsId}/chats`)).map(chat => new ChatDto(chat)),
  findById: async (userId, profileSettingsId, id) => new ChatDto(await client.get(`/users/${userId}/profile-settings/${profileSettingsId}/chats/${id}`)),
  update: async (userId, profileSettingsId, id, chat) => new ChatDto(await client.put(`/users/${userId}/profile-settings/${profileSettingsId}/chats/${id}`, chat)),
  generateTitle: async (userId, profileSettingsId, id, request) => new ChatDto(await client.post(`/users/${userId}/profile-settings/${profileSettingsId}/chats/${id}/title`, request)),
  delete: (userId, profileSettingsId, id) => client.delete(`/users/${userId}/profile-settings/${profileSettingsId}/chats/${id}`),
  addRound: (userId, profileSettingsId, chatId, round) => client.post(`/users/${userId}/profile-settings/${profileSettingsId}/chats/${chatId}/rounds`, round),
  usage: (userId, profileSettingsId, chatId) => client.get(`/users/${userId}/profile-settings/${profileSettingsId}/chats/${chatId}/usage`),
  getHistory: async (userId, profileSettingsId, chatId) => {
    const payload = await client.get(`/users/${userId}/profile-settings/${profileSettingsId}/chats/${chatId}/history`);
    const history = typeof payload === "string" ? JSON.parse(payload) : payload;
    return history.map(item => new ChatHistoryDto(item));
  }
});
