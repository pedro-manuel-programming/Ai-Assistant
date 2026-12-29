package com.example.harnness.Models.Llm.capabilities;

import com.example.harnness.Models.Llm.Contracts.LlmModelDto;
import com.example.harnness.Models.Llm.Contracts.LlmOptions;
import com.example.harnness.Models.Llm.LlmFactory;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/**
 * Validates model capabilities against the requesting user's provider catalog.
 * Validation reports errors; capability probes and output defaults are best effort.
 */
@Service
@RequiredArgsConstructor
public class ModelCapabilityService {

    // Credentials can change the available modalities, so derive them only from user-scoped metadata.
    private record ModelKey(ProviderPath path, String model, Long userId) {}

    private final LlmFactory llmFactory;
    private final Map<ModelKey, LlmModelDto> models = new ConcurrentHashMap<>();

    public void validate(String path, String model, List<String> requestedModalities) {
        validate(path, model, requestedModalities, null);
    }

    public void validate(String path, String model, List<String> requestedModalities, Long userId) {
        if (requestedModalities == null || requestedModalities.isEmpty()) return;
        Set<String> supported = modalities(loadModel(path, model, userId), "input_modalities");
        for (String modality : requestedModalities) {
            if (!supported.contains(modality)) {
                throw new ResponseStatusException(
                        HttpStatus.UNPROCESSABLE_ENTITY,
                        "Model '" + model + "' does not support " + modality + " input");
            }
        }
    }

    public boolean supportsInput(String path, String model, String modality) {
        return supportsInput(path, model, modality, null);
    }

    public boolean supportsInput(String path, String model, String modality, Long userId) {
        try {
            return modalities(loadModel(path, model, userId), "input_modalities")
                    .contains(modality.toLowerCase());
        } catch (RuntimeException exception) {
            return false;
        }
    }

    public void validateTextOutput(String path, String model) {
        validateTextOutput(path, model, null);
    }

    public void validateTextOutput(String path, String model, Long userId) {
        Set<String> supported = modalities(loadModel(path, model, userId), "output_modalities");
        if (!supported.isEmpty() && !supported.contains("text")) {
            throw new ResponseStatusException(
                    HttpStatus.UNPROCESSABLE_ENTITY, "Model '" + model + "' does not support text output");
        }
    }

    public boolean supportsTools(String path, String model) {
        return supportsTools(path, model, null);
    }

    public boolean supportsTools(String path, String model, Long userId) {
        try {
            List<String> parameters = loadModel(path, model, userId).getSupportedParameters();
            return parameters != null
                    && parameters.stream()
                            .anyMatch(parameter ->
                                    "tools".equalsIgnoreCase(parameter) || "tool_choice".equalsIgnoreCase(parameter));
        } catch (RuntimeException exception) {
            return false;
        }
    }

    public void applyOutputDefaults(String path, String model, LlmOptions options) {
        applyOutputDefaults(path, model, options, null);
    }

    public void applyOutputDefaults(String path, String model, LlmOptions options, Long userId) {
        if (options == null || options.getOutputModalities() != null) return;

        try {
            Set<String> output = modalities(loadModel(path, model, userId), "output_modalities");
            if (output.contains("audio")) {
                options.setOutputModalities(List.of("text", "audio"));
                return;
            }
            if (output.contains("image")) {
                options.setOutputModalities(List.of("text", "image"));
            }
        } catch (RuntimeException ignored) {
            // Capability lookup must not hide the provider's own response when metadata is unavailable.
        }
    }

    private LlmModelDto loadModel(String path, String model, Long userId) {
        return models.computeIfAbsent(new ModelKey(ProviderPath.parse(path), model, userId), this::fetchModel);
    }

    private LlmModelDto fetchModel(ModelKey key) {
        ProviderPath path = key.path();
        List<LlmModelDto> catalog;
        try {
            catalog = llmFactory.create(path.format(), key.userId()).list(path.provider());
        } catch (RuntimeException exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Unable to load model capabilities for provider: " + path.provider(),
                    exception);
        }

        return catalog.stream()
                .filter(candidate -> key.model().equals(candidate.getId()))
                .findFirst()
                .orElseThrow(
                        () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Model not found: " + key.model()));
    }

    private Set<String> modalities(LlmModelDto metadata, String key) {
        Object values = metadata.getArchitecture() == null
                ? null
                : metadata.getArchitecture().get(key);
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
