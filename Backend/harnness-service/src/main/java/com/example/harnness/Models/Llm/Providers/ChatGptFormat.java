package com.example.harnness.Models.Llm.Providers;

import com.example.harnness.Models.Llm.Contracts.*;
import com.fasterxml.jackson.databind.JsonNode;
import com.openai.client.OpenAIClient;
import com.openai.client.OpenAIClientImpl;
import com.openai.core.ClientOptions;
import com.openai.errors.OpenAIServiceException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.api.Advisor;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.content.Media;
import org.springframework.ai.openai.http.okhttp.SpringAiOpenAiHttpClient;
import org.springframework.ai.openai.responses.OpenAiResponsesChatModel;
import org.springframework.ai.openai.responses.OpenAiResponsesChatOptions;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.http.HttpStatus;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Flux;

public class ChatGptFormat implements Llm {
    private static final Logger log = LoggerFactory.getLogger(ChatGptFormat.class);
    private final ChatGptSessions sessions;
    private final long user;
    private final String apiBaseUrl;

    public ChatGptFormat(ChatGptSessions sessions, long user) {
        this(sessions, user, ChatGptSessions.RESOURCE);
    }

    ChatGptFormat(ChatGptSessions sessions, long user, String apiBaseUrl) {
        this.sessions = sessions;
        this.user = user;
        this.apiBaseUrl = apiBaseUrl;
    }

    private OpenAIClient client(String provider) {
        if (!"openai".equals(provider)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Use chatgpt/openai");
        return new OpenAIClientImpl(ClientOptions.builder()
                .httpClient(SpringAiOpenAiHttpClient.builder().build())
                .baseUrl(apiBaseUrl)
                .apiKey(sessions.access(user))
                .build());
    }

    @Override
    public List<LlmModelDto> list(String provider) {
        JsonNode catalog;
        try {
            var response = client(provider).withOptions(o -> o.timeout(Duration.ofSeconds(30)))
                    .models().list().response();
            // ChatGPT plan catalogs use a models extension instead of the SDK's data array.
            var entries = response._additionalProperties().get("models");
            catalog = entries == null ? null : entries.convert(JsonNode.class);
        } catch (OpenAIServiceException e) {
            throw failure(e);
        }
        if (catalog == null || !catalog.isArray())
            throw new IllegalStateException("Invalid ChatGPT model catalog");
        List<LlmModelDto> models = new ArrayList<>();
        for (var entry : catalog) {
            String slug = entry.path("slug").asText("");
            if (!slug.isBlank() && "list".equals(entry.path("visibility").asText(""))) {
                List<String> reasoningEfforts = reasoningEfforts(entry);
                models.add(new LlmModelDto(
                        slug,
                        entry.path("display_name").asText(slug),
                        null,
                        null,
                        Map.of(
                                "input_modalities",
                                List.of("text", "image", "file"),
                                "output_modalities",
                                List.of("text")),
                        List.of("tools", "tool_choice"),
                        Map.of(),
                        reasoningEfforts,
                        "openai"));
            }
        }
        return models;
    }

    private static List<String> reasoningEfforts(JsonNode entry) {
        for (var levels : List.of(entry.path("supported_reasoning_levels"), entry.path("supported_reasoning_efforts"),
                entry.path("reasoning_efforts"), entry.path("reasoning_effort_values"),
                entry.at("/reasoning/supported_efforts"), entry.at("/capabilities/reasoning/supported_efforts"))) {
            if (!levels.isArray()) continue;
            List<String> efforts = new ArrayList<>();
            for (var level : levels) {
                var effort = level.isObject() ? level.path("effort") : level;
                if (effort.isTextual() && !effort.asText().isBlank()) efforts.add(effort.asText());
            }
            return efforts.stream().distinct().toList();
        }
        return List.of();
    }

    @Override
    public Flux<LlmResponse> call(
            String provider,
            String system,
            String prompt,
            LlmOptions options,
            List<Advisor> advisors,
            List<ToolCallback> tools,
            List<Media> media,
            List<MultipartFile> files) {
        return call(provider, system, prompt, options, advisors, tools, media);
    }

    @Override
    public Flux<LlmResponse> call(
            String provider,
            String system,
            String prompt,
            LlmOptions options,
            List<Advisor> advisors,
            List<ToolCallback> tools,
            List<Media> media) {
        OpenAIClient client = client(provider);
        var builder = OpenAiResponsesChatOptions.builder().model(options.getModel());
        String effort = options.getReasoningEffort();
        if (effort != null && !effort.isBlank()) builder.reasoningEffort(effort);
        OpenAiResponsesChatOptions chatOptions = builder.build();
        OpenAiResponsesChatModel chatModel = OpenAiResponsesChatModel.builder()
                .openAiClient(client)
                .openAiClientAsync(client.async())
                .options(chatOptions)
                .build();
        List<ChatResponse> chunks = new ArrayList<>();
        AtomicBoolean completed = new AtomicBoolean();
        List<Message> messages = new ArrayList<>();
        if (system != null && !system.isBlank()) messages.add(new SystemMessage(system));
        UserMessage.Builder userMessage = UserMessage.builder().text(prompt);
        if (media != null && !media.isEmpty()) userMessage.media(media);
        messages.add(userMessage.build());
        var request = ChatClient.builder(chatModel).build().prompt().messages(messages);
        if (tools != null && !tools.isEmpty()) request.toolCallbacks(tools);
        if (advisors != null && !advisors.isEmpty()) request.advisors(advisors);
        return request.stream()
                .chatResponse()
                .doOnNext(response -> {
                    chunks.add(response);
                    if (response.getMetadata() != null && response.getMetadata().getUsage() != null)
                        completed.set(true);
                })
                .mapNotNull(this::customResponse)
                .concatWith(reactor.core.publisher.Mono.defer(() -> completed.get()
                        ? reactor.core.publisher.Mono.just(lastResponse(chunks))
                        : reactor.core.publisher.Mono.error(
                                new IllegalStateException("ChatGPT stream ended before completion"))))
                .onErrorMap(OpenAIServiceException.class, this::failure);
    }

    private LlmResponse customResponse(ChatResponse response) {
        var output = response.getResult() == null ? null : response.getResult().getOutput();
        if (output == null || output.getText() == null || output.getText().isEmpty()) return null;
        return LlmResponse.builder().metadata(false).text(output.getText()).build();
    }

    private LlmResponse lastResponse(List<ChatResponse> chunks) {
        Usage usage = null;
        for (int index = chunks.size() - 1; index >= 0 && usage == null; index--) {
            if (chunks.get(index).getMetadata() != null)
                usage = chunks.get(index).getMetadata().getUsage();
        }
        var builder = LlmResponse.builder().metadata(true);
        if (usage != null)
            builder.native_tokens(usage.getNativeUsage())
                    .input_tokens(usage.getPromptTokens())
                    .output_tokens(usage.getCompletionTokens());
        return builder.build();
    }

    private ResponseStatusException failure(OpenAIServiceException e) {
        log.warn("ChatGPT API rejected request with status {}", e.statusCode());
        return switch (e.statusCode()) {
            case 401, 403 -> new ResponseStatusException(
                    HttpStatus.CONFLICT, "Reconnect ChatGPT and authorize plan usage");
            case 429 -> new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "ChatGPT usage limit reached");
            default -> new ResponseStatusException(HttpStatus.BAD_GATEWAY, "ChatGPT request failed");
        };
    }
}
