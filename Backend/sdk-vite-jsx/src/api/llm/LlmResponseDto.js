export class LlmResponseDto {
  constructor({ metadata = false, text = null, native_tokens = null, input_tokens = 0, output_tokens = 0, ...rest } = {}) {
    this.metadata = metadata;
    this.text = text;
    this.native_tokens = native_tokens;
    this.input_tokens = input_tokens;
    this.output_tokens = output_tokens;
    Object.assign(this, rest);
  }
}
