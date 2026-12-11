export class ResponseDto {
  constructor({ id = null, content = null, consumed = null, ...rest } = {}) {
    this.id = id;
    this.content = content;
    this.consumed = consumed;
    Object.assign(this, rest);
  }
}
