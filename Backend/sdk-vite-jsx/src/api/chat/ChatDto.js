export class ChatDto {
  constructor({ id = null, name = null, description = null, createdDate = null, pinned = false, ...rest } = {}) {
    this.id = id;
    this.name = name;
    this.description = description;
    this.createdDate = createdDate;
    this.pinned = pinned;
    Object.assign(this, rest);
  }
}
