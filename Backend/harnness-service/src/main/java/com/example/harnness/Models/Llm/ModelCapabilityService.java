package com.example.harnness.Models.Llm;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.core.env.Environment;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

import com.fasterxml.jackson.databind.JsonNode;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ModelCapabilityService {

    private final Environment environment;
    private final Map<String, Set<String>> inputModalities = new ConcurrentHashMap<>();

    public void validate(String path, String model, List<String> requestedModalities) {
        if (requestedModalities == null || requestedModalities.isEmpty()) return;
        String[] parts = path.split("/", 2);
        if (parts.length != 2 || !"open_router".equals(parts[1])) return;

        Set<String> supported = inputModalities.computeIfAbsent(model, this::loadModalities);
        for (String modality : requestedModalities) {
            if (!supported.contains(modality)) {
                throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                        "Model '" + model + "' does not support " + modality + " input");
            }
        }
    }

    private Set<String> loadModalities(String model) {
        String baseUrl = environment.getRequiredProperty("open_router.base_url");
        String apiKey = environment.getRequiredProperty("open_router.api_key");
        JsonNode response = RestClient.builder().baseUrl(baseUrl)
                .defaultHeader("Authorization", "Bearer " + apiKey)
                .build().get().uri("/models").retrieve().body(JsonNode.class);
        if (response == null || !response.has("data")) return Set.of();
        for (JsonNode candidate : response.get("data")) {
            if (model.equals(candidate.path("id").asText())) {
                Set<String> modalities = new HashSet<>();
                candidate.path("architecture").path("input_modalities")
                        .forEach(value -> modalities.add(value.asText()));
                return modalities;
            }
        }
        throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Model not found: " + model);
    }
}
