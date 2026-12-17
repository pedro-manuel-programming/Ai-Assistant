import { LlmModelDto } from "../llm/LlmModelDto.js";

export const createDecisionsController = client => ({
  listModels: async params => (await client.get("/decisions/listModels", params)).map(model => new LlmModelDto(model)),
});
