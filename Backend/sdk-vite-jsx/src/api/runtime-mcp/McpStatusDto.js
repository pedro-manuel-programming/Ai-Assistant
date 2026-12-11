export class McpStatusDto {
  constructor({ mcpId = null, name = null, status = null, lastHealthCheck = null, lastError = null, ...rest } = {}) {
    this.mcpId = mcpId;
    this.name = name;
    this.status = status;
    this.lastHealthCheck = lastHealthCheck;
    this.lastError = lastError;
    Object.assign(this, rest);
  }
}
