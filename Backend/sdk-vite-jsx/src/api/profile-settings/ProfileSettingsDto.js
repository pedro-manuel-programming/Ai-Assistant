export class ProfileSettingsDto {
  constructor({ id = null, name = null, description = null, documents_url_uploader = null, documentsUrlUploader = null, ...rest } = {}) {
    this.id = id;
    this.name = name;
    this.description = description;
    this.documentsUrlUploader = documents_url_uploader ?? documentsUrlUploader;
    Object.assign(this, rest);
  }
}
