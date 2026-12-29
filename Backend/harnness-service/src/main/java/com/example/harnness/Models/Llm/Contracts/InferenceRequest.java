package com.example.harnness.Models.Llm.Contracts;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import lombok.Builder;
import org.springframework.web.multipart.MultipartFile;

/**
 * Inputs for one inference call. The authenticated user ID is passed separately.
 * Null pruning flags leave the corresponding policy unspecified, unlike explicit false.
 */
@Builder
public record InferenceRequest(
        String providerPath,
        String model,
        String systemPrompt,
        String userPrompt,
        LlmOptions options,
        String profile,
        Long chatId,
        Set<String> filters,
        List<MultipartFile> files,
        Boolean pruneContext,
        Boolean pruneTools,
        Boolean pruneSkills,
        String modelCallId,
        List<String> inputMediaUrls) {

    public boolean includesHistory() {
        return filters.contains("full-chat");
    }

    /** Supplies empty collections and a correlation ID when omitted by the client. */
    public InferenceRequest {
        filters = filters == null ? Set.of() : filters;
        files = files == null ? List.of() : files;
        inputMediaUrls = inputMediaUrls == null ? List.of() : inputMediaUrls;
        modelCallId =
                modelCallId == null || modelCallId.isBlank() ? UUID.randomUUID().toString() : modelCallId.trim();
    }
}
