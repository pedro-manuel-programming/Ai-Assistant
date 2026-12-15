import { McpStatusDto } from "./McpStatusDto.js";

export const createRuntimeMcpController = client => {
  const userAndValue = (userOrValue, value) =>
    value === undefined ? [client.email, userOrValue] : [userOrValue, value];
  const userAndValues = (userOrFirst, firstOrSecond, second) =>
    second === undefined
      ? [client.email, userOrFirst, firstOrSecond]
      : [userOrFirst, firstOrSecond, second];

  return {
  start: (userOrMcpName, mcpName) => {
    const [user, name] = userAndValue(userOrMcpName, mcpName);
    return client.post(`/mcp/users/${user}/mcps/${name}/start`);
  },
  stop: (userOrMcpName, mcpName) => {
    const [user, name] = userAndValue(userOrMcpName, mcpName);
    return client.post(`/mcp/users/${user}/mcps/${name}/stop`);
  },
  restart: (userOrMcpName, mcpName) => {
    const [user, name] = userAndValue(userOrMcpName, mcpName);
    return client.post(`/mcp/users/${user}/mcps/${name}/restart`);
  },
  reload: (userOrMcpName, mcpName) => {
    const [user, name] = userAndValue(userOrMcpName, mcpName);
    return client.post(`/mcp/users/${user}/mcps/${name}/reload`);
  },
  setEnabled: (userOrMcpName, mcpNameOrEnabled, enabled) => {
    const [user, name, value] = userAndValues(userOrMcpName, mcpNameOrEnabled, enabled);
    return client.put(`/mcp/users/${user}/mcps/${name}/enabled`, undefined, { enabled: value });
  },
  setLoadPolicy: (userOrMcpName, mcpNameOrPolicy, policy) => {
    const [user, name, value] = userAndValues(userOrMcpName, mcpNameOrPolicy, policy);
    return client.put(`/mcp/users/${user}/mcps/${name}/load-policy`, undefined, { policy: value });
  },
  getStatuses: async (user = client.email) => (await client.get(`/mcp/users/${user}/mcps/status`)).map(status => new McpStatusDto(status))
  };
};
