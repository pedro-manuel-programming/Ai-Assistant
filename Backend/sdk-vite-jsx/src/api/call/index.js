import { CallDto } from "./CallDto.js";

export const createCallController = client => ({
  create: async (userId, profileSettingsId, chatId, call) => new CallDto(await client.post(`/users/${userId}/profile-settings/${profileSettingsId}/chats/${chatId}/calls`, call)),
  findAll: async (userId, profileSettingsId, chatId) => (await client.get(`/users/${userId}/profile-settings/${profileSettingsId}/chats/${chatId}/calls`)).map(call => new CallDto(call)),
  findById: async (userId, profileSettingsId, chatId, id) => new CallDto(await client.get(`/users/${userId}/profile-settings/${profileSettingsId}/chats/${chatId}/calls/${id}`)),
  update: async (userId, profileSettingsId, chatId, id, call) => new CallDto(await client.put(`/users/${userId}/profile-settings/${profileSettingsId}/chats/${chatId}/calls/${id}`, call)),
  delete: (userId, profileSettingsId, chatId, id) => client.delete(`/users/${userId}/profile-settings/${profileSettingsId}/chats/${chatId}/calls/${id}`)
});
