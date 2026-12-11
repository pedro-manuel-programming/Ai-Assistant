export class LabDto {
  constructor({ id = null, name = null, description = null, documentsUrlUploader = null, chats = [], ...rest } = {}) {
    this.id = id;
    this.name = name;
    this.description = description;
    this.documentsUrlUploader = documentsUrlUploader;
    this.chats = chats;
    Object.assign(this, rest);
  }
}
