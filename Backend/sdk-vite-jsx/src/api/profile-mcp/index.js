import { McpDto } from "./McpDto.js";

export const createProfileMcpController = client => ({
  create: async (userId, profileSettingsId, mcp) => new McpDto(await client.post(`/users/${userId}/profile-settings/${profileSettingsId}/mcps`, mcp)),
  findAll: async (userId, profileSettingsId) => (await client.get(`/users/${userId}/profile-settings/${profileSettingsId}/mcps`)).map(mcp => new McpDto(mcp)),
  findById: async (userId, profileSettingsId, id) => new McpDto(await client.get(`/users/${userId}/profile-settings/${profileSettingsId}/mcps/${id}`)),
  update: async (userId, profileSettingsId, id, mcp) => new McpDto(await client.put(`/users/${userId}/profile-settings/${profileSettingsId}/mcps/${id}`, mcp)),
  delete: (userId, profileSettingsId, id) => client.delete(`/users/${userId}/profile-settings/${profileSettingsId}/mcps/${id}`)
});
