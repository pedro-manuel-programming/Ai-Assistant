export class LabDto {
  constructor({ id = null, name = null, description = null, documentsUrlUploader = null, documentsUrlDownloader = null, chatNameNominator = null, chats = [], ...rest } = {}) {
    this.id = id;
    this.name = name;
    this.description = description;
    this.documentsUrlUploader = documentsUrlUploader;
    this.documentsUrlDownloader = documentsUrlDownloader;
    this.chatNameNominator = chatNameNominator;
    this.chats = chats;
    Object.assign(this, rest);
  }
}
