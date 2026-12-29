package com.example.harnness.Models.Llm;

import com.example.harnness.Models.Llm.Contracts.Llm;
import com.example.harnness.Models.Llm.Providers.ChatGptFormat;
import com.example.harnness.Models.Llm.Providers.ChatGptSessions;
import com.example.harnness.Models.Llm.Providers.OpenAiFormat;
import com.example.harnness.Models.Llm.Security.Guardrails;
import com.example.harnness.Models.Llm.credentials.LlmProviderCredentialService;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Getter
public class LlmFactory {

    private final Environment environment;
    private final LlmOptionsMapper llmOptionsMapper;
    private final Guardrails guardrails;
    private final LlmProviderCredentialService credentialService;
    private final ChatGptSessions chatGptSessions;

    public Llm create(String api_format) {
        return create(api_format, null);
    }

    public Llm create(String api_format, Long userId) {
        switch (api_format) {
            case "chatgpt":
                if (userId == null) throw new IllegalStateException("ChatGPT requires an authenticated user");
                return new ChatGptFormat(chatGptSessions, userId);
            case "open-ai":
                return new OpenAiFormat(environment, llmOptionsMapper, guardrails, credentialService, userId);
            default:
                throw new IllegalArgumentException("Unsupported LLM API format: " + api_format);
        }
    }
}
