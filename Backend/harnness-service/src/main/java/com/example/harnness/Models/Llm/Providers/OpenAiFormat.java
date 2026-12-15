package com.example.harnness.Models.Llm.Providers;

import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Locale;
import java.net.URI;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.api.Advisor;
import org.springframework.ai.chat.client.advisor.api.StreamAdvisor;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.content.Media;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.http.okhttp.SpringAiOpenAiHttpClient;
import com.openai.client.OpenAIClient;
import com.openai.client.OpenAIClientImpl;
import com.openai.core.ClientOptions;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.core.env.Environment;
import org.springframework.web.client.RestClient;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.codec.ServerSentEvent;

import com.example.harnness.Models.Llm.LlmOptionsMapper;
import com.example.harnness.Models.Llm.Advisor.MainAdvisor;
import com.example.harnness.Models.Llm.Contracts.Llm;
import com.example.harnness.Models.Llm.Contracts.LlmOptions;
import com.example.harnness.Models.Llm.Contracts.LlmResponse;
import com.example.harnness.Models.Llm.Contracts.LlmModelDto;
import com.example.harnness.Models.Llm.Contracts.LlmMediaDto;
import com.example.harnness.Models.Llm.Security.Guardrails;
import tools.jackson.databind.JsonNode;

import lombok.RequiredArgsConstructor;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@RequiredArgsConstructor 
public class OpenAiFormat implements Llm{

    private final Environment environment;
    private final LlmOptionsMapper llmOptionsMapper;
    private final Guardrails guardrails;

    @Override
    public Flux<LlmResponse> call(
        String provider,
        String system_prompt,
        String user_prompt,
        LlmOptions options,
        List<Advisor> advisor,
        List<ToolCallback> tools,
        List<Media> media,
        List<MultipartFile> files
    ) {
        if (!files.isEmpty() && "openrouter".equalsIgnoreCase(
                environment.getProperty(provider + ".document_transport", "spring-ai"))) {
            return openRouterDocumentCall(provider, system_prompt, user_prompt, options, files);
        }
        return streamCall(provider, system_prompt, user_prompt, options, advisor, tools, media);
    }

    private Flux<LlmResponse> openRouterDocumentCall(
        String provider,
        String systemPrompt,
        String userPrompt,
        LlmOptions options,
        List<MultipartFile> files
    ) {
        try {
            List<Map<String, Object>> content = new ArrayList<>();
            content.add(Map.of("type", "text", "text", userPrompt));
            for (MultipartFile file : files) {
                String contentType = file.getContentType() == null
                        ? "application/octet-stream"
                        : file.getContentType();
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
            if (pdfEngine != null && files.stream().anyMatch(file ->
                    "application/pdf".equalsIgnoreCase(file.getContentType()))) {
                payload.put("plugins", List.of(Map.of(
                        "id", "file-parser",
                        "pdf", Map.of("engine", pdfEngine))));
            }

            String baseUrl = environment.getRequiredProperty(provider + ".base_url");
            String apiKey = environment.getRequiredProperty(provider + ".api_key");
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
                    .map(this::documentResponse);
        } catch (Exception exception) {
            return Flux.error(new IllegalArgumentException("Unable to prepare document request", exception));
        }
    }

    private Map<String, Object> toOpenRouterPart(MultipartFile file, String contentType) throws Exception {
        String base64 = Base64.getEncoder().encodeToString(file.getBytes());
        String dataUrl = "data:" + contentType + ";base64," + base64;
        String normalizedType = contentType.toLowerCase(Locale.ROOT);

        if (normalizedType.startsWith("image/")) {
            return Map.of(
                    "type", "image_url",
                    "image_url", Map.of("url", dataUrl));
        }
        if (normalizedType.startsWith("audio/")) {
            String format = normalizedType.substring("audio/".length());
            return Map.of(
                    "type", "input_audio",
                    "input_audio", Map.of("data", base64, "format", format));
        }
        if (normalizedType.startsWith("video/")) {
            return Map.of(
                    "type", "video_url",
                    "video_url", Map.of("url", dataUrl));
        }

        return Map.of(
                "type", "file",
                "file", Map.of(
                        "filename", file.getOriginalFilename() == null ? "attachment" : file.getOriginalFilename(),
                        "file_data", dataUrl));
    }

    private LlmResponse documentResponse(String data) {
        try {
            JsonNode root = new tools.jackson.databind.ObjectMapper().readTree(data);
            String text = root.path("choices").path(0).path("delta").path("content").asText("");
            return LlmResponse.builder().metadata(false).text(text).build();
        } catch (Exception exception) {
            throw new IllegalStateException("Unable to parse document response", exception);
        }
    }
    
    @Override
    public List<LlmModelDto> list(String provider) {

        String baseUrl = environment.getRequiredProperty(
                provider + ".base_url"
        );

        String apiKey = environment.getRequiredProperty(
                provider + ".api_key"
        );

        RestClient restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .defaultHeader("Authorization", "Bearer " + apiKey)
                .build();

        JsonNode response = restClient.get()
            .uri("/models")
            .retrieve()
            .body(JsonNode.class);

        if (response == null || !response.has("data")) {
            return List.of();
        }

        List<LlmModelDto> models = new ArrayList<>();
        response.get("data").forEach(model -> models.add(new LlmModelDto(
                model.path("id").asText(),
                model.path("name").asText(model.path("id").asText()),
                model.has("created") ? model.get("created").asLong() : null,
                model.has("context_length") ? model.get("context_length").asLong() : null,
                model.has("architecture") ? new tools.jackson.databind.ObjectMapper().convertValue(model.get("architecture"), Map.class) : Map.of(),
                model.has("supported_parameters") ? new tools.jackson.databind.ObjectMapper().convertValue(model.get("supported_parameters"), List.class) : List.of(),
                model.has("pricing") ? new tools.jackson.databind.ObjectMapper().convertValue(model.get("pricing"), Map.class) : Map.of())));
        return models;
    }

    @Override
    public Flux<LlmResponse> call(
        String provider,
        String system_prompt,
        String user_prompt,
        LlmOptions options,
        List<Advisor> advisor,
        List<ToolCallback> tools,
        List<Media> media
    ) {
        return call(provider, system_prompt, user_prompt, options, advisor, tools, media, List.of());
    }

    private Flux<LlmResponse> streamCall(
        String provider,
        String system_prompt,
        String user_prompt,
        LlmOptions options,
        List<Advisor> advisor,
        List<ToolCallback> tools,
        List<Media> media
    ) {

        String baseUrl = environment.getRequiredProperty(
                provider + ".base_url"
        );

        String apiKey = environment.getRequiredProperty(
                provider + ".api_key"
        );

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
        advisors.add(new MainAdvisor(guardrails));

        if(advisor != null && !advisor.isEmpty()){
            advisors.addAll(advisor);
        }

        if(tools == null){
            tools = new ArrayList<>();
        }
        tools = guardrails.wrapTools(tools, system_prompt);

        ChatClient chatClient = ChatClient.builder(openAiChatModel).build();
        var prompt = chatClient.prompt();
        List<ChatResponse> chunkList = new ArrayList<>();
        List<Message> messages = new ArrayList<>();
        if (system_prompt != null && !system_prompt.isBlank()) {
            messages.add(new SystemMessage(system_prompt));
        }
        UserMessage.Builder userMessage = UserMessage.builder().text(user_prompt);
        if (media != null && !media.isEmpty()) userMessage.media(media);
        messages.add(userMessage.build());

        return prompt
                .messages(messages)
                .options(llmOptionsMapper.toOpenAiChatOptions(options))
                .toolCallbacks(tools)
                .advisors(advisors)
                .stream()
                .chatResponse()
                .doOnNext(chunk -> everyResponse(chunk, chunkList))
                .mapNotNull(this::customResponse)
                .concatWith(Mono.defer(() -> Mono.just(lastResponse(chunkList))))
                .onErrorResume(exception -> {
                    String message = rootMessage(exception);
                    if (message.toLowerCase().contains("tool execution denied")
                            || message.toLowerCase().contains("tool execution was not allowed")) {
                        return Flux.just(LlmResponse.builder()
                                .metadata(false)
                                .text(message)
                                .build());
                    }
                    return Flux.error(exception);
                });
    }

    private void everyResponse(ChatResponse chunk, List<ChatResponse> chunkList){
        chunkList.add(
            chunk
        );
    }

    private LlmResponse customResponse(ChatResponse response){
        var output = response.getResult() == null ? null : response.getResult().getOutput();
        if (output == null) {
            return LlmResponse.builder().metadata(false).text("").build();
        }
        List<LlmMediaDto> media = output.getMedia() == null
                ? List.of()
                : output.getMedia().stream()
                .map(this::toMediaDto)
                .toList();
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
            byte[] bytes = data instanceof byte[] raw
                    ? raw
                    : media.getDataAsByteArray();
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

    private LlmResponse lastResponse(List<ChatResponse> chunkList){

        if (chunkList.isEmpty()) {
            return LlmResponse.builder().metadata(true).build();
        }
        ChatResponse lastResponse = chunkList.get(chunkList.size()-1);
        var usage = lastResponse.getMetadata() == null
                ? null
                : lastResponse.getMetadata().getUsage();
        var builder = LlmResponse.builder().metadata(true);
        if (usage != null) {
            builder.native_tokens(usage.getNativeUsage())
                    .input_tokens(usage.getPromptTokens())
                    .output_tokens(usage.getCompletionTokens());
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
