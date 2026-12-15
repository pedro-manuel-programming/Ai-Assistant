import { FileDto } from "./FileDto.js";

export const createFileController = client => ({
  upload: async (userId, labId, file) => {
    const form = new FormData();
    form.append("file", file);
    return new FileDto(await client.post(`/users/${userId}/profile-settings/${labId}/files`, form));
  },
  findAll: async (userId, labId) =>
    (await client.get(`/users/${userId}/profile-settings/${labId}/files`)).map(file => new FileDto(file)),
  downloadUrl: (userId, labId, name) =>
    `${client.baseUrl}/users/${userId}/profile-settings/${labId}/files/${encodeURIComponent(name)}`,
  delete: (userId, labId, name) =>
    client.delete(`/users/${userId}/profile-settings/${labId}/files/${encodeURIComponent(name)}`)
});
