export class ChatHistoryDto {
  constructor({ question = null, response = null } = {}) {
    this.question = question;
    this.response = response;
  }
}
