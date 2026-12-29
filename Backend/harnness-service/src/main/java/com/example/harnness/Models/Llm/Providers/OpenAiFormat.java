package com.example.harnness.Models.Llm.Providers;

import com.example.harnness.Models.Llm.Advisor.MainAdvisor;
import com.example.harnness.Models.Llm.Contracts.Llm;
import com.example.harnness.Models.Llm.Contracts.LlmMediaDto;
import com.example.harnness.Models.Llm.Contracts.LlmModelDto;
import com.example.harnness.Models.Llm.Contracts.LlmOptions;
import com.example.harnness.Models.Llm.Contracts.LlmResponse;
import com.example.harnness.Models.Llm.LlmOptionsMapper;
import com.example.harnness.Models.Llm.Security.Guardrails;
import com.example.harnness.Models.Llm.credentials.LlmProviderCredentialService;
import com.openai.client.OpenAIClient;
import com.openai.client.OpenAIClientImpl;
import com.openai.core.ClientOptions;
import java.net.URI;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.api.Advisor;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.content.Media;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.http.okhttp.SpringAiOpenAiHttpClient;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.core.env.Environment;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.web.client.RestClient;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import tools.jackson.databind.JsonNode;

@RequiredArgsConstructor
public class OpenAiFormat implements Llm {

    private final Environment environment;
    private final LlmOptionsMapper llmOptionsMapper;
    private final Guardrails guardrails;
    private final LlmProviderCredentialService credentialService;
    private final Long userId;

    @Override
    public Flux<LlmResponse> call(
            String provider,
            String systemPrompt,
            String userPrompt,
            LlmOptions options,
            List<Advisor> advisors,
            List<ToolCallback> tools,
            List<Media> media,
            List<MultipartFile> files) {
        if (!files.isEmpty()
                && "openrouter"
                        .equalsIgnoreCase(environment.getProperty(provider + ".document_transport", "spring-ai"))) {
            return openRouterDocumentCall(provider, systemPrompt, userPrompt, options, files);
        }
        return streamCall(provider, systemPrompt, userPrompt, options, advisors, tools, media);
    }

    private Flux<LlmResponse> openRouterDocumentCall(
            String provider, String systemPrompt, String userPrompt, LlmOptions options, List<MultipartFile> files) {
        try {
            List<Map<String, Object>> content = new ArrayList<>();
            content.add(Map.of("type", "text", "text", userPrompt));
            for (MultipartFile file : files) {
                String contentType = file.getContentType() == null ? "application/octet-stream" : file.getContentType();
                content.add(toOpenRouterPart(file, contentType));
            }

            List<Map<String, Object>> messages = new ArrayList<>();
            if (systemPrompt != null && !systemPrompt.isBlank()) {
                messages.add(Map.of("role", "system", "content", systemPrompt));
            }
            messages.add(Map.of("role", "user", "content", content));

            Map<String, Object> payload = new HashMap<>();
            payload.put("model", options.getModel());
            payload.put("messages", messages);
            payload.put("stream", true);
            String pdfEngine = environment.getProperty(provider + ".pdf_engine");
            if (pdfEngine != null
                    && files.stream().anyMatch(file -> "application/pdf".equalsIgnoreCase(file.getContentType()))) {
                payload.put("plugins", List.of(Map.of("id", "file-parser", "pdf", Map.of("engine", pdfEngine))));
            }

            String baseUrl = environment.getRequiredProperty(provider + ".base_url");
            String apiKey = credentialService.resolveApiKey(userId, provider);
            return WebClient.builder()
                    .baseUrl(baseUrl)
                    .defaultHeaders(headers -> headers.setBearerAuth(apiKey))
                    .build()
                    .post()
                    .uri("/chat/completions")
                    .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                    .accept(org.springframework.http.MediaType.TEXT_EVENT_STREAM)
                    .bodyValue(payload)
                    .retrieve()
                    .bodyToFlux(new ParameterizedTypeReference<ServerSentEvent<String>>() {})
                    .filter(event -> event.data() != null)
                    .map(ServerSentEvent::data)
                    .filter(data -> data != null && !"[DONE]".equals(data))
                    .map(this::parseDocumentChunk);
        } catch (Exception exception) {
            return Flux.error(new IllegalArgumentException("Unable to prepare document request", exception));
        }
    }

    private Map<String, Object> toOpenRouterPart(MultipartFile file, String contentType) throws Exception {
        String base64 = Base64.getEncoder().encodeToString(file.getBytes());
        String dataUrl = "data:" + contentType + ";base64," + base64;
        String normalizedType = contentType.toLowerCase(Locale.ROOT);

        if (normalizedType.startsWith("image/")) {
            return Map.of("type", "image_url", "image_url", Map.of("url", dataUrl));
        }
        if (normalizedType.startsWith("audio/")) {
            String format = normalizedType.substring("audio/".length());
            return Map.of("type", "input_audio", "input_audio", Map.of("data", base64, "format", format));
        }
        if (normalizedType.startsWith("video/")) {
            return Map.of("type", "video_url", "video_url", Map.of("url", dataUrl));
        }

        return Map.of(
                "type",
                "file",
                "file",
                Map.of(
                        "filename",
                        file.getOriginalFilename() == null ? "attachment" : file.getOriginalFilename(),
                        "file_data",
                        dataUrl));
    }

    private LlmResponse parseDocumentChunk(String data) {
        try {
            JsonNode root = new tools.jackson.databind.ObjectMapper().readTree(data);
            String text =
                    root.path("choices").path(0).path("delta").path("content").asText("");
            return LlmResponse.builder().metadata(false).text(text).build();
        } catch (Exception exception) {
            throw new IllegalStateException("Unable to parse document response", exception);
        }
    }

    @Override
    public List<LlmModelDto> list(String provider) {

        String baseUrl = environment.getRequiredProperty(provider + ".base_url");

        String apiKey = credentialService.resolveApiKey(userId, provider);

        RestClient restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .defaultHeader("Authorization", "Bearer " + apiKey)
                .build();

        JsonNode response = restClient.get().uri("/models").retrieve().body(JsonNode.class);

        if (response == null || !response.has("data")) {
            return List.of();
        }

        List<LlmModelDto> models = new ArrayList<>();
        response.get("data")
                .forEach(model -> {
                    List<String> supportedParameters = model.has("supported_parameters")
                            ? new tools.jackson.databind.ObjectMapper().convertValue(model.get("supported_parameters"), List.class)
                            : List.of();
                    List<String> reasoningEfforts = model.has("reasoning_efforts")
                            ? new tools.jackson.databind.ObjectMapper().convertValue(model.get("reasoning_efforts"), List.class)
                            : model.has("reasoning_effort_values")
                                    ? new tools.jackson.databind.ObjectMapper().convertValue(model.get("reasoning_effort_values"), List.class)
                                    : model.path("reasoning").has("supported_efforts")
                                            ? new tools.jackson.databind.ObjectMapper().convertValue(model.path("reasoning").get("supported_efforts"), List.class)
                                    : supportedParameters.stream().anyMatch(value -> "reasoning_effort".equalsIgnoreCase(value)
                                            || "reasoning".equalsIgnoreCase(value))
                                             ? List.of("low", "medium", "high") : List.of();
                    models.add(new LlmModelDto(
                        model.path("id").asText(),
                        model.path("name").asText(model.path("id").asText()),
                        model.has("created") ? model.get("created").asLong() : null,
                        model.has("context_length")
                                ? model.get("context_length").asLong()
                                : null,
                        model.has("architecture")
                                ? new tools.jackson.databind.ObjectMapper()
                                        .convertValue(model.get("architecture"), Map.class)
                                : Map.of(),
                        supportedParameters,
                        model.has("pricing")
                                ? new tools.jackson.databind.ObjectMapper()
                                        .convertValue(model.get("pricing"), Map.class)
                                : Map.of(), reasoningEfforts, null));
                });
        return models;
    }

    @Override
    public Flux<LlmResponse> call(
            String provider,
            String systemPrompt,
            String userPrompt,
            LlmOptions options,
            List<Advisor> advisors,
            List<ToolCallback> tools,
            List<Media> media) {
        return call(provider, systemPrompt, userPrompt, options, advisors, tools, media, List.of());
    }

    private Flux<LlmResponse> streamCall(
            String provider,
            String systemPrompt,
            String userPrompt,
            LlmOptions options,
            List<Advisor> additionalAdvisors,
            List<ToolCallback> tools,
            List<Media> media) {

        String baseUrl = environment.getRequiredProperty(provider + ".base_url");

        String apiKey = credentialService.resolveApiKey(userId, provider);

        OpenAIClient openAiClient = new OpenAIClientImpl(ClientOptions.builder()
                .httpClient(SpringAiOpenAiHttpClient.builder().build())
                .baseUrl(baseUrl)
                .apiKey(apiKey)
                .build());

        OpenAiChatModel openAiChatModel = OpenAiChatModel.builder()
                .openAiClient(openAiClient)
                .openAiClientAsync(openAiClient.async())
                .build();

        List<Advisor> advisors = new ArrayList<>();
        MainAdvisor mainAdvisor = new MainAdvisor(guardrails, systemPrompt);
        advisors.add(mainAdvisor);

        if (additionalAdvisors != null) {
            advisors.addAll(additionalAdvisors);
        }

        if (tools == null) {
            tools = new ArrayList<>();
        }
        tools = guardrails.wrapTools(tools, systemPrompt);

        ChatClient chatClient = ChatClient.builder(openAiChatModel).build();
        var prompt = chatClient.prompt();
        List<ChatResponse> chunks = new ArrayList<>();
        List<Message> messages = new ArrayList<>();
        if (systemPrompt != null && !systemPrompt.isBlank()) {
            messages.add(new SystemMessage(systemPrompt));
        }
        UserMessage.Builder userMessage = UserMessage.builder().text(userPrompt);
        if (media != null && !media.isEmpty()) userMessage.media(media);
        messages.add(userMessage.build());

        return prompt
                .messages(messages)
                .options(llmOptionsMapper.toOpenAiChatOptions(options))
                .toolCallbacks(tools)
                .advisors(advisors)
                .stream()
                .chatResponse()
                .doOnNext(chunks::add)
                .mapNotNull(this::toContentResponse)
                .concatWith(Mono.fromSupplier(() -> buildUsageResponse(chunks, mainAdvisor.reportedCost())))
                .onErrorResume(exception -> {
                    String message = rootMessage(exception);
                    if (message.toLowerCase().contains("tool execution denied")
                            || message.toLowerCase().contains("tool execution was not allowed")) {
                        return Flux.just(LlmResponse.builder()
                                .metadata(false)
                                .text(message)
                                .build());
                    }
                    if (message.toLowerCase().contains("upstream idle timeout")) {
                        return Flux.just(LlmResponse.builder()
                                .metadata(false)
                                .text(
                                        "The model provider timed out while waiting for a response. Please retry the request.")
                                .build());
                    }
                    return Flux.error(exception);
                });
    }

    private LlmResponse toContentResponse(ChatResponse response) {
        var output = response.getResult() == null ? null : response.getResult().getOutput();
        if (output == null) {
            return LlmResponse.builder().metadata(false).text("").build();
        }
        List<LlmMediaDto> media = output.getMedia() == null
                ? List.of()
                : output.getMedia().stream().map(this::toMediaDto).toList();
        return LlmResponse.builder()
                .metadata(false)
                .text(output.getText())
                .media(media)
                .build();
    }

    private LlmMediaDto toMediaDto(Media media) {
        String mediaType = media.getMimeType().toString();
        Object data = media.getData();
        String name = media.getName();
        if (data instanceof URI uri) {
            return new LlmMediaDto(mediaType, null, uri.toString(), name);
        }
        try {
            byte[] bytes = data instanceof byte[] raw ? raw : media.getDataAsByteArray();
            return new LlmMediaDto(
                    mediaType,
                    "data:" + mediaType + ";base64," + Base64.getEncoder().encodeToString(bytes),
                    null,
                    name);
        } catch (RuntimeException exception) {
            throw new IllegalStateException("Unable to serialize model media output", exception);
        } catch (Exception exception) {
            throw new IllegalStateException("Unable to serialize model media output", exception);
        }
    }

    private LlmResponse buildUsageResponse(List<ChatResponse> chunks, java.math.BigDecimal cost) {
        if (chunks.isEmpty()) {
            return LlmResponse.builder().metadata(true).build();
        }
        Usage usage = null;
        for (int index = chunks.size() - 1; index >= 0 && usage == null; index--) {
            var metadata = chunks.get(index).getMetadata();
            if (metadata != null) usage = metadata.getUsage();
        }
        var builder = LlmResponse.builder().metadata(true).cost(cost);
        if (usage != null) {
            builder.native_tokens(usage.getNativeUsage())
                    .input_tokens(usage.getPromptTokens())
                    .output_tokens(usage.getCompletionTokens());
        }
        if (cost != null && (usage == null || usage.getNativeUsage() == null)) {
            builder.native_tokens(Map.of("cost", cost));
        }
        return builder.build();
    }

    private String rootMessage(Throwable exception) {
        Throwable root = exception;
        while (root.getCause() != null && root.getCause() != root) {
            root = root.getCause();
        }
        return root.getMessage() == null ? root.getClass().getSimpleName() : root.getMessage();
    }
}
