import { QuestionDto } from "./QuestionDto.js";
import { ResponseDto } from "./ResponseDto.js";

export class CallDto {
  constructor({ id = null, createdDate = null, hasResponse = false, question = null, response = null, ...rest } = {}) {
    this.id = id;
    this.createdDate = createdDate;
    this.hasResponse = hasResponse;
    this.question = question ? new QuestionDto(question) : null;
    this.response = response ? new ResponseDto(response) : null;
    Object.assign(this, rest);
  }
}
