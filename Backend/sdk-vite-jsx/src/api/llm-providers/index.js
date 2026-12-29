export const createLlmProvidersController = client => ({
  saveKey: (userId, providerName, apiKey) => client.post(
    `/users/${userId}/llm-providers/${encodeURIComponent(providerName)}/key`,
    { apiKey },
  ),
  chatGptLogin: () => client.post("/llm/chatgpt/login"),
  chatGptStatus: () => client.get("/llm/chatgpt/status"),
  chatGptLogout: () => client.delete("/llm/chatgpt/session"),
});
