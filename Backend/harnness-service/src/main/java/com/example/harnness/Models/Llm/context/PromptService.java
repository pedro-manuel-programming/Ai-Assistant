package com.example.harnness.Models.Llm.context;

import com.example.harnness.Files.FileStorageService;
import com.example.harnness.Models.Llm.Contracts.InferenceRequest;
import com.example.harnness.ProfileSettings.Chat.ChatHistoryDto;
import com.example.harnness.ProfileSettings.Skill.Skill;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

/** Builds the structured prompts shared by providers, advisors and tool guardrails. */
@Service
@RequiredArgsConstructor
public class PromptService {

    private final ObjectMapper objectMapper;
    private final FileStorageService fileStorageService;

    public String createSystemPrompt(Long userId, Long profileSettingsId, String systemPrompt) {
        return createSystemPrompt(userId, profileSettingsId, systemPrompt, List.of());
    }

    public String createSystemPrompt(Long userId, Long profileSettingsId, String systemPrompt, List<Skill> skills) {
        try {
            return objectMapper.writeValueAsString(new SystemPrompt(
                    new UserData(userId, profileSettingsId),
                    systemPrompt,
                    skills == null
                            ? List.of()
                            : skills.stream()
                                    .map(skill -> new SkillPrompt(
                                            skill.getName(), skill.getDescription(), skill.getContent()))
                                    .toList()));
        } catch (JacksonException exception) {
            throw new IllegalStateException("Unable to create system prompt", exception);
        }
    }

    public static SystemPrompt splitSystemPrompt(String systemPrompt) {
        try {
            return new ObjectMapper().readValue(systemPrompt, SystemPrompt.class);
        } catch (JacksonException | IllegalArgumentException exception) {
            throw new IllegalArgumentException("Invalid system prompt JSON", exception);
        }
    }

    public record SystemPrompt(
            @JsonProperty("user-data") UserData userData,
            @JsonProperty("user-custom-system-prompt") String userCustomSystemPrompt,
            @JsonProperty("skills") List<SkillPrompt> skills) {}

    public record SkillPrompt(String name, String description, String content) {}

    public record UserData(Long userId, Long profileSettingsId) {}

    /** History used to select tools is not necessarily requested in the final prompt. */
    public String prepareUserPrompt(InferenceRequest request, List<ChatHistoryDto> history) {
        String context = request.includesHistory() ? serializeHistory(history) : "";
        return addRuntimeContext(
                context + inputMediaPrompt(request.inputMediaUrls()) + "<Current-Question>" + request.userPrompt());
    }

    private String serializeHistory(List<ChatHistoryDto> history) {
        try {
            normalizeHistoryUrls(history);
            return objectMapper.writeValueAsString(history);
        } catch (JacksonException exception) {
            throw new IllegalStateException("Could not serialize model chat context", exception);
        }
    }

    public String addRuntimeContext(String userPrompt) {
        String currentTime = ZonedDateTime.now().format(DateTimeFormatter.ISO_ZONED_DATE_TIME);
        return "<Runtime-Context><Current-Date-Time>" + currentTime + "</Current-Date-Time></Runtime-Context>\n"
                + userPrompt;
    }

    private String inputMediaPrompt(List<String> inputMediaUrls) {
        if (inputMediaUrls == null || inputMediaUrls.isEmpty()) return "";
        StringBuilder prompt = new StringBuilder("<Uploaded-Media>\n");
        for (String url : inputMediaUrls) {
            if (url != null && !url.isBlank()) {
                prompt.append("<Image-URL>")
                        .append(fileStorageService.toPublicUrl(url))
                        .append("</Image-URL>\n");
            }
        }
        return prompt.append("</Uploaded-Media>\n").toString();
    }

    private void normalizeHistoryUrls(List<ChatHistoryDto> history) {
        for (ChatHistoryDto item : history) {
            if (item.getQuestion() == null || item.getQuestion().getAttachments() == null) continue;
            item.getQuestion()
                    .getAttachments()
                    .forEach(attachment -> attachment.setPath(fileStorageService.toPublicUrl(attachment.getPath())));
        }
    }
}
