export class GlobalContextDto {
  constructor({ id = null, name = null, description = null, content = null, ...rest } = {}) {
    this.id = id;
    this.name = name;
    this.description = description;
    this.content = content;
    Object.assign(this, rest);
  }
}
