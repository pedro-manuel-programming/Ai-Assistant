package com.example.harnness.Models.Decisions.Providers;

import com.example.harnness.Models.Decisions.Contracts.DecisionProvider;
import com.example.harnness.Models.Decisions.Contracts.DecisionRequest;
import com.example.harnness.Models.Decisions.Contracts.DecisionResponse;
import com.example.harnness.Models.Llm.Contracts.LlmModelDto;
import com.example.harnness.Models.Llm.credentials.LlmProviderCredentialService;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.client.WebClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

public class OpenRouterDecisionProvider implements DecisionProvider {

    private final LlmProviderCredentialService credentialService;
    private final Long userId;

    public OpenRouterDecisionProvider(LlmProviderCredentialService credentialService, Long userId) {
        this.credentialService = credentialService;
        this.userId = userId;
    }

    @Override
    public DecisionResponse decide(String provider, DecisionRequest request) {
        String baseUrl = "https://openrouter.ai/api/v1";
        String apiKey = credentialService.resolveApiKey(userId, provider);
        return WebClient.builder()
                .baseUrl(baseUrl)
                .defaultHeaders(headers -> headers.setBearerAuth(apiKey))
                .build()
                .post()
                .uri("/decisions")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(request)
                .retrieve()
                .onStatus(status -> status.isError(), response -> response.bodyToMono(String.class)
                        .defaultIfEmpty("No error body returned")
                        .map(body -> new IllegalStateException(
                                "OpenRouter Decisions API returned " + response.statusCode() + ": " + body)))
                .bodyToMono(DecisionResponse.class)
                .block();
    }

    @Override
    public List<LlmModelDto> listModels(String provider) {
        String baseUrl = "https://openrouter.ai/api/v1";
        String apiKey = credentialService.resolveApiKey(userId, provider);
        JsonNode response = WebClient.builder()
                .baseUrl(baseUrl)
                .defaultHeaders(headers -> headers.setBearerAuth(apiKey))
                .build()
                .get()
                .uri(uriBuilder -> uriBuilder
                        .path("/models")
                        .queryParam("output_modalities", "decisions")
                        .build())
                .retrieve()
                .bodyToMono(JsonNode.class)
                .block();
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
                                : Map.of(),
                        model.has("supported_parameters")
                                ? mapper.convertValue(model.get("supported_parameters"), List.class)
                                : List.of(),
                        model.has("pricing") ? mapper.convertValue(model.get("pricing"), Map.class) : Map.of())));
        return models;
    }
}
