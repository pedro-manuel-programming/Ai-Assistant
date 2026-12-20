package com.example.harnness.Models.Llm;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.example.harnness.Models.Llm.Contracts.LlmModelDto;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ModelCapabilityService {

    private final LlmFactory llmFactory;
    private final Map<String, Set<String>> inputModalities = new ConcurrentHashMap<>();
    private final Map<String, LlmModelDto> models = new ConcurrentHashMap<>();

    public void validate(String path, String model, List<String> requestedModalities) {
        if (requestedModalities == null || requestedModalities.isEmpty()) return;
        String[] parts = path == null ? new String[0] : path.split("/", 2);
        if (parts.length != 2 || parts[0].isBlank() || parts[1].isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid LLM provider path: " + path);
        }

        String cacheKey = path + ":" + model;
        Set<String> supported = inputModalities.computeIfAbsent(
                cacheKey,
                ignored -> modalities(loadModel(parts[0], parts[1], model), "input_modalities"));
        for (String modality : requestedModalities) {
            if (!supported.contains(modality)) {
                throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                        "Model '" + model + "' does not support " + modality + " input");
            }
        }
    }

    public boolean supportsInput(String path, String model, String modality) {
        try {
            String[] parts = path == null ? new String[0] : path.split("/", 2);
            if (parts.length != 2) return false;
            return modalities(loadModel(parts[0], parts[1], model), "input_modalities")
                    .contains(modality.toLowerCase());
        } catch (RuntimeException exception) {
            return false;
        }
    }

    public void validateTextOutput(String path, String model) {
        String[] parts = path == null ? new String[0] : path.split("/", 2);
        if (parts.length != 2 || parts[0].isBlank() || parts[1].isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid LLM provider path: " + path);
        }

        Set<String> supported = modalities(loadModel(parts[0], parts[1], model), "output_modalities");
        if (!supported.isEmpty() && !supported.contains("text")) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "Model '" + model + "' does not support text output");
        }
    }

    public boolean supportsTools(String path, String model) {
        try {
            String[] parts = path == null ? new String[0] : path.split("/", 2);
            if (parts.length != 2) return false;
            List<String> parameters = loadModel(parts[0], parts[1], model).getSupportedParameters();
            return parameters != null && parameters.stream().anyMatch(parameter ->
                    "tools".equalsIgnoreCase(parameter) || "tool_choice".equalsIgnoreCase(parameter));
        } catch (RuntimeException exception) {
            return false;
        }
    }

    public void applyOutputDefaults(String path, String model, com.example.harnness.Models.Llm.Contracts.LlmOptions options) {
        if (options == null || options.getOutputModalities() != null) return;
        String[] parts = path == null ? new String[0] : path.split("/", 2);
        if (parts.length != 2 || parts[0].isBlank() || parts[1].isBlank()) return;

        try {
            Set<String> output = modalities(loadModel(parts[0], parts[1], model), "output_modalities");
            if (output.contains("image")) {
                options.setOutputModalities(List.of("text", "image"));
            }
        } catch (RuntimeException ignored) {
            // Capability lookup must not hide the provider's own response when metadata is unavailable.
        }
    }

    private LlmModelDto loadModel(String format, String provider, String model) {
        String cacheKey = format + ":" + provider + ":" + model;
        return models.computeIfAbsent(cacheKey, ignored -> fetchModel(format, provider, model));
    }

    private LlmModelDto fetchModel(String format, String provider, String model) {
        List<LlmModelDto> models;
        try {
            models = llmFactory.create(format).list(provider);
        } catch (RuntimeException exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Unable to load model capabilities for provider: " + provider,
                    exception);
        }

        return models.stream()
                .filter(candidate -> model.equals(candidate.getId()))
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Model not found: " + model));
    }

    private Set<String> modalities(LlmModelDto metadata, String key) {
        Object values = metadata.getArchitecture() == null ? null : metadata.getArchitecture().get(key);
        if (!(values instanceof Iterable<?> modalities)) {
            return Set.of();
        }

        Set<String> supported = new HashSet<>();
        for (Object modality : modalities) {
            supported.add(String.valueOf(modality).toLowerCase());
        }
        return supported;
    }
}
