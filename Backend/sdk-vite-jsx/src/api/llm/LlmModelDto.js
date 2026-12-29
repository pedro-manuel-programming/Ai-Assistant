export class LlmModelDto {
  constructor({ id = null, name = null, created = null, contextLength = null, architecture = {}, supportedParameters = [], pricing = {}, provider = null, ...rest } = {}) {
    this.id = id;
    this.name = name;
    this.created = created;
    this.contextLength = contextLength;
    this.architecture = architecture;
    this.supportedParameters = supportedParameters;
    this.pricing = pricing;
    this.provider = provider;
    Object.assign(this, rest);
  }
}
