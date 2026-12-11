package com.example.harnness.Models.Llm.Providers;

import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.api.Advisor;
import org.springframework.ai.chat.client.advisor.api.StreamAdvisor;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.content.Media;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.api.OpenAiApi;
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
import com.example.harnness.Models.Llm.Security.Guardrails;
import com.fasterxml.jackson.databind.JsonNode;

import lombok.RequiredArgsConstructor;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@RequiredArgsConstructor 
public class OpenAiFormat implements Llm{

    private final Environment environment;
    private final LlmOptionsMapper llmOptionsMapper;
    private final Guardrails guardrails;
    private List<ChatResponse> chunkList = new ArrayList<>();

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
        return call(provider, system_prompt, user_prompt, options, advisor, tools, media);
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
                String data = "data:" + contentType + ";base64," +
                        Base64.getEncoder().encodeToString(file.getBytes());
                content.add(Map.of(
                        "type", "file",
                        "file", Map.of(
                                "filename", file.getOriginalFilename(),
                                "file_data", data)));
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

    private LlmResponse documentResponse(String data) {
        try {
            JsonNode root = new com.fasterxml.jackson.databind.ObjectMapper().readTree(data);
            String text = root.path("choices").path(0).path("delta").path("content").asText("");
            return LlmResponse.builder().metadata(false).text(text).build();
        } catch (Exception exception) {
            throw new IllegalStateException("Unable to parse document response", exception);
        }
    }
    
    @Override
    public List<String> list(String provider) {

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

        return response.get("data").findValuesAsText("id");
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

        String baseUrl = environment.getRequiredProperty(
                provider + ".base_url"
        );

        String apiKey = environment.getRequiredProperty(
                provider + ".api_key"
        );

        String chatBaseUrl = baseUrl.endsWith("/v1")
                ? baseUrl.substring(0, baseUrl.length() - 3)
                : baseUrl;

        OpenAiApi openAiApi = OpenAiApi.builder()
            .baseUrl(chatBaseUrl)
            .apiKey(apiKey)
            .build();

        OpenAiChatModel openAiChatModel = OpenAiChatModel.builder()
        .openAiApi(openAiApi)
        .build();

        List<Advisor> advisors = new ArrayList<>();
        advisors.add(new MainAdvisor(guardrails));

        if(advisor != null && !advisor.isEmpty()){
            advisors.addAll(advisor);
        }

        if(tools == null){
            tools = new ArrayList<>();
        }

        ChatClient chatClient = ChatClient.builder(openAiChatModel).build();
        var prompt = chatClient.prompt();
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
                .doOnNext(this::everyResponse)
                .mapNotNull(this::customResponse)
                .concatWith(Mono.defer(() -> Mono.just(lastResponse())));
    }

    private void everyResponse(ChatResponse chunk){
        chunkList.add(
            chunk
        );
    }

    private LlmResponse customResponse(ChatResponse response){
        return LlmResponse.builder()
                    .metadata(false)
                    .text(response.getResult().getOutput().getText())
                    .build();
    }

    private LlmResponse lastResponse(){

        ChatResponse lastResponse = chunkList.get(chunkList.size()-1);

        return LlmResponse.builder()
                        .metadata(true)
                        .native_tokens(lastResponse.getMetadata().getUsage().getNativeUsage())
                        .input_tokens(lastResponse.getMetadata().getUsage().getPromptTokens())
                        .output_tokens(lastResponse.getMetadata().getUsage().getCompletionTokens())
                        .build();
    }
}
