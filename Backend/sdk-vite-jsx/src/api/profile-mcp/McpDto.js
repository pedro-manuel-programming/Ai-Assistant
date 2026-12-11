export class McpDto {
  constructor({
    id = null,
    name = null,
    type = null,
    arguments: mcpArguments = null,
    loadPolicy = null,
    enabled = false,
    restartOnFailure = false,
    environment = null,
    ...rest
  } = {}) {
    this.id = id;
    this.name = name;
    this.type = type;
    this.arguments = mcpArguments;
    this.loadPolicy = loadPolicy;
    this.enabled = enabled;
    this.restartOnFailure = restartOnFailure;
    this.environment = environment;
    Object.assign(this, rest);
  }
}
