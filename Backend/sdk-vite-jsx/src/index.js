import { HarnnessClient } from "./client.js";
import { createUserController } from "./api/user/index.js";
import { createProfileSettingsController } from "./api/profile-settings/index.js";
import { createProfileMcpController } from "./api/profile-mcp/index.js";
import { createRuntimeMcpController } from "./api/runtime-mcp/index.js";
import { createGlobalContextController } from "./api/global-context/index.js";
import { createChatController } from "./api/chat/index.js";
import { createCallController } from "./api/call/index.js";
import { createLlmController } from "./api/llm/index.js";
import { createFileController } from "./api/files/index.js";
import { createNativeToolsController } from "./api/native-tools/index.js";
import { createDecisionsController } from "./api/decisions/index.js";
import { createSkillController } from "./api/skill/index.js";
import { createLlmProvidersController } from "./api/llm-providers/index.js";
import { createSystemPromptController } from "./api/system-prompts/index.js";

export const createHarnnessClient = options => {
  const client = new HarnnessClient(options);
  return {
    client,
    auth: {
      register: body => client.authenticate("/auth/register", body),
      login: body => client.authenticate("/auth/login", body),
      google: credential => client.authenticate("/auth/google", { credential }),
      refresh: () => client.refreshAuthentication(),
      logout: () => client.clearAuthentication(),
      getIdentity: () => client.getIdentity()
    },
    users: createUserController(client),
    profileSettings: createProfileSettingsController(client),
    profileMcps: createProfileMcpController(client),
    runtimeMcps: createRuntimeMcpController(client),
    globalContext: createGlobalContextController(client),
    chats: createChatController(client),
    calls: createCallController(client),
    llm: createLlmController(client),
    llmProviders: createLlmProvidersController(client),
    files: createFileController(client),
    nativeTools: createNativeToolsController(client)
    ,decisions: createDecisionsController(client),
    skills: createSkillController(client)
    ,systemPrompts: createSystemPromptController(client)
  };
};

export { HarnnessClient } from "./client.js";
export { ApiError } from "./errors/index.js";
export { createPersistentStore, STORAGE_KEY } from "./store/persistentStore.js";
export { UserDto } from "./api/user/UserDto.js";
export { ProfileSettingsDto } from "./api/profile-settings/ProfileSettingsDto.js";
export { McpDto } from "./api/profile-mcp/McpDto.js";
export { McpStatusDto } from "./api/runtime-mcp/McpStatusDto.js";
export { GlobalContextDto } from "./api/global-context/GlobalContextDto.js";
export { ChatDto } from "./api/chat/ChatDto.js";
export { ChatHistoryDto } from "./api/chat/ChatHistoryDto.js";
export { CallDto } from "./api/call/CallDto.js";
export { QuestionDto } from "./api/call/QuestionDto.js";
export { ResponseDto } from "./api/call/ResponseDto.js";
export { LlmResponseDto } from "./api/llm/LlmResponseDto.js";
export { FileDto } from "./api/files/FileDto.js";
export { SkillDto } from "./api/skill/SkillDto.js";
export { SystemPromptDto } from "./api/system-prompts/SystemPromptDto.js";
