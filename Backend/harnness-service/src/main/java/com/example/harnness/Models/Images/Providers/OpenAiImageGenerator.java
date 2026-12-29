package com.example.harnness.Models.Images.Providers;

import com.example.harnness.Models.Images.Contracts.ImageGenerator;
import com.example.harnness.Models.Llm.Contracts.LlmMediaDto;
import com.example.harnness.Models.Llm.Contracts.LlmModelDto;
import com.example.harnness.Models.Llm.Contracts.LlmOptions;
import com.example.harnness.Models.Llm.Contracts.LlmResponse;
import com.example.harnness.Models.Llm.credentials.LlmProviderCredentialService;
import java.net.URI;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.content.Media;
import org.springframework.core.env.Environment;
import org.springframework.web.client.RestClient;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Flux;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Slf4j
public class OpenAiImageGenerator implements ImageGenerator {

    private final LlmProviderCredentialService credentialService;
    private final Long userId;
    private final Environment environment;

    public OpenAiImageGenerator(Environment environment, LlmProviderCredentialService credentialService, Long userId) {
        this.environment = environment;
        this.credentialService = credentialService;
        this.userId = userId;
    }

    @Override
    public Flux<LlmResponse> generate(String provider, String prompt, LlmOptions options, List<Media> media) {
        try {
            Map<String, Object> payload = new HashMap<>();
            payload.put("model", options.getModel());
            payload.put("prompt", prompt);
            payload.put("response_format", "b64_json");
            if (media != null && !media.isEmpty()) {
                payload.put(
                        "input_references",
                        media.stream()
                                .filter(item -> item.getMimeType().toString().startsWith("image/"))
                                .map(this::imageReference)
                                .toList());
            }

            String baseUrl = environment.getRequiredProperty(provider + ".base_url");
            String apiKey = credentialService.resolveApiKey(userId, provider);
            return WebClient.builder()
                    .baseUrl(baseUrl)
                    .defaultHeaders(headers -> headers.setBearerAuth(apiKey))
                    .codecs(configurer -> configurer.defaultCodecs().maxInMemorySize(50 * 1024 * 1024))
                    .build()
                    .post()
                    .uri("/images/generations")
                    .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                    .bodyValue(payload)
                    .retrieve()
                    .onStatus(status -> status.isError(), response -> response.bodyToMono(String.class)
                            .defaultIfEmpty("No error body returned")
                            .map(body -> new IllegalStateException(
                                    "Image API returned " + response.statusCode() + ": " + body)))
                    .bodyToMono(JsonNode.class)
                    .doOnError(exception -> log.error(
                            "Image generation request failed: {}",
                            exception.getClass().getSimpleName()))
                    .map(this::imageResponse)
                    .flux();
        } catch (Exception exception) {
            log.error(
                    "Unable to prepare image request: {}", exception.getClass().getSimpleName());
            return Flux.error(new IllegalArgumentException("Unable to prepare image request", exception));
        }
    }

    @Override
    public List<LlmModelDto> listModels(String provider) {
        String baseUrl = environment.getRequiredProperty(provider + ".base_url");
        String apiKey = credentialService.resolveApiKey(userId, provider);
        JsonNode response = RestClient.builder()
                .baseUrl(baseUrl)
                .defaultHeader("Authorization", "Bearer " + apiKey)
                .build()
                .get()
                .uri("/models")
                .retrieve()
                .body(JsonNode.class);
        if (response == null || !response.has("data")) return Collections.emptyList();
        ObjectMapper mapper = new ObjectMapper();
        List<LlmModelDto> models = new ArrayList<>();
        response.get("data")
                .forEach(model -> models.add(new LlmModelDto(
                        model.path("id").asText(),
                        model.path("name").asText(model.path("id").asText()),
                        model.has("created") ? model.get("created").asLong() : null,
                        model.has("context_length")
                                ? model.get("context_length").asLong()
                                : null,
                        model.has("architecture")
                                ? mapper.convertValue(model.get("architecture"), Map.class)
                                : Collections.emptyMap(),
                        model.has("supported_parameters")
                                ? mapper.convertValue(model.get("supported_parameters"), List.class)
                                : List.of(),
                        model.has("pricing")
                                ? mapper.convertValue(model.get("pricing"), Map.class)
                                : Collections.emptyMap())));
        return models;
    }

    private Map<String, Object> imageReference(Media media) {
        String mediaType = media.getMimeType().toString();
        String data = media.getData() instanceof URI uri
                ? uri.toString()
                : "data:" + mediaType + ";base64," + Base64.getEncoder().encodeToString(media.getDataAsByteArray());
        return Map.of("type", "image_url", "image_url", Map.of("url", data));
    }

    private LlmResponse imageResponse(JsonNode response) {
        List<LlmMediaDto> media = new ArrayList<>();
        response.path("data").forEach(image -> {
            String mediaType = image.path("media_type").asText("image/png");
            String url = image.path("url").asText(null);
            String base64 = image.path("b64_json").asText(null);
            String data = base64 == null || base64.isBlank() ? null : "data:" + mediaType + ";base64," + base64;
            media.add(new LlmMediaDto(mediaType, data, url, "generated-image"));
        });
        return LlmResponse.builder().metadata(false).text("").media(media).build();
    }
}
