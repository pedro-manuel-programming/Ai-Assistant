import { ProfileSettingsDto } from "./ProfileSettingsDto.js";

export const createProfileSettingsController = client => ({
  create: async (userId, profile) => new ProfileSettingsDto(await client.post(`/users/${userId}/profile-settings`, profile)),
  findAll: async userId => (await client.get(`/users/${userId}/profile-settings`)).map(profile => new ProfileSettingsDto(profile)),
  findById: async (userId, id) => new ProfileSettingsDto(await client.get(`/users/${userId}/profile-settings/${id}`)),
  update: async (userId, id, profile) => new ProfileSettingsDto(await client.put(`/users/${userId}/profile-settings/${id}`, profile)),
  delete: (userId, id) => client.delete(`/users/${userId}/profile-settings/${id}`)
});
