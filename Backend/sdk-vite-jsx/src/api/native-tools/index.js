export const createNativeToolsController = client => ({
  findAll: (userId, profileSettingsId) =>
    client.get(`/users/${userId}/profile-settings/${profileSettingsId}/native-tools`),
  updateParameter: (userId, profileSettingsId, toolId, parameterId, value) =>
    client.put(
      `/users/${userId}/profile-settings/${profileSettingsId}/native-tools/${toolId}/parameters/${parameterId}`,
      { value },
    )
});
