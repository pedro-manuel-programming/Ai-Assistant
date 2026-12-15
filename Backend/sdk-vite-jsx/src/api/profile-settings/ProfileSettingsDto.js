export class ProfileSettingsDto {
  constructor({ id = null, name = null, description = null, documents_url_uploader = null, documentsUrlUploader = null, documents_url_downloader = null, documentsUrlDownloader = null, chat_name_nominator = null, chatNameNominator = null, ...rest } = {}) {
    this.id = id;
    this.name = name;
    this.description = description;
    this.documentsUrlUploader = documents_url_uploader ?? documentsUrlUploader;
    this.documentsUrlDownloader = documents_url_downloader ?? documentsUrlDownloader;
    this.chatNameNominator = chat_name_nominator ?? chatNameNominator;
    Object.assign(this, rest);
  }
}
