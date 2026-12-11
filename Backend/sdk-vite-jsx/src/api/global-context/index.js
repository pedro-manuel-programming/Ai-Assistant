import { GlobalContextDto } from "./GlobalContextDto.js";

export const createGlobalContextController = client => ({
  create: async (userId, profileSettingsId, context) => new GlobalContextDto(await client.post(`/users/${userId}/profile-settings/${profileSettingsId}/global-context`, context)),
  find: async (userId, profileSettingsId) => new GlobalContextDto(await client.get(`/users/${userId}/profile-settings/${profileSettingsId}/global-context`)),
  update: async (userId, profileSettingsId, context) => new GlobalContextDto(await client.put(`/users/${userId}/profile-settings/${profileSettingsId}/global-context`, context)),
  delete: (userId, profileSettingsId) => client.delete(`/users/${userId}/profile-settings/${profileSettingsId}/global-context`)
});
