export class FileDto {
  constructor({ name = null, size = 0, contentType = "application/octet-stream", uploaderUrl = null, downloaderUrl = null } = {}) {
    this.name = name;
    this.size = size;
    this.contentType = contentType;
    this.uploaderUrl = uploaderUrl;
    this.downloaderUrl = downloaderUrl;
  }
}
