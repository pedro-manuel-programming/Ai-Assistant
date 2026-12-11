export class QuestionDto {
  constructor({ id = null, content = null, ...rest } = {}) {
    this.id = id;
    this.content = content;
    Object.assign(this, rest);
  }
}
