import { SkillDto } from "./SkillDto.js";

export const createSkillController = client => ({
  create: async (userId, profileSettingsId, skill) => new SkillDto(await client.post(`/users/${userId}/profile-settings/${profileSettingsId}/skills`, skill)),
  findAll: async (userId, profileSettingsId) => (await client.get(`/users/${userId}/profile-settings/${profileSettingsId}/skills`)).map(skill => new SkillDto(skill)),
  update: async (userId, profileSettingsId, id, skill) => new SkillDto(await client.put(`/users/${userId}/profile-settings/${profileSettingsId}/skills/${id}`, skill)),
  delete: (userId, profileSettingsId, id) => client.delete(`/users/${userId}/profile-settings/${profileSettingsId}/skills/${id}`),
});
