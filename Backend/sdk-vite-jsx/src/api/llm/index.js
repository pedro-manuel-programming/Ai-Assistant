import { LlmResponseDto } from "./LlmResponseDto.js";

export const createLlmController = client => ({
  listModels: params => client.get("/llm/listModels", params),
  call: params => mapStream(client.stream("/llm/call", { params })),
  userCall: params => mapStream(client.stream("/llm/userCall", {
    params: { user: client.email, ...params }
  })),
  userCallMultipart: (params, files = []) => {
    const form = new FormData();
    Object.entries({ user: client.email, ...params }).forEach(([key, value]) => {
      if (value !== undefined && value !== null) form.append(key, Array.isArray(value) ? value.join(",") : value);
    });
    files.forEach(file => form.append("files", file));
    return mapStream(client.stream("/llm/userCall", {
      method: "POST",
      body: form
    }));
  }
});

async function* mapStream(stream) {
  for await (const chunk of stream) {
    yield typeof chunk === "object" && chunk !== null
      ? new LlmResponseDto(chunk)
      : chunk;
  }
}
