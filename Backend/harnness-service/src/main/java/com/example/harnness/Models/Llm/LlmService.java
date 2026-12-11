package com.example.harnness.Models.Llm;

import java.util.List;
import java.util.Set;
import java.util.ArrayList;
import java.util.Locale;

import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.content.Media;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.stereotype.Service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.annotation.JsonProperty;

import com.example.harnness.Models.Llm.Contracts.LlmOptions;
import com.example.harnness.Models.Llm.Contracts.LlmResponse;
import com.example.harnness.ProfileSettings.ProfileSettingsService;
import com.example.harnness.ProfileSettings.Chat.ChatService;
import com.example.harnness.Tools.Mcp.Status.McpRuntimeService;
import com.example.harnness.User.UserService;

import lombok.RequiredArgsConstructor;
import reactor.core.publisher.Flux;

@Service
@RequiredArgsConstructor
public class LlmService {

    private final LlmFactory llmFactory;
    private final ModelCapabilityService modelCapabilityService;
    private final McpRuntimeService mcpRuntimeService;
    private final ChatService chatService;
    private final UserService userService;
    private final ProfileSettingsService profileSettingsService;
    private final ObjectMapper objectMapper;

    //path = format/provider
    //open-ai/open-router
    public List<String> listModels(String path){
        String[] provider_parts = path.split("/");
        String format = provider_parts[0];
        String provider = provider_parts[1];

        return llmFactory.create(format).list(provider);
    }

    public Flux<LlmResponse> call(
            String path,
            String model,
            String systemPrompt,
            String userPrompt,
            LlmOptions options
        ) {

        String[] providerParts = splitPath(path);
        String format = providerParts[0];
        String provider = providerParts[1];

        options = initOptions(options, model);

        return llmFactory.create(format)
                .call(provider, createSystemPrompt(null, null, systemPrompt), userPrompt,
                        options, null, null, List.of());
    }

    public Flux<LlmResponse> userCall(
        String user,
        String path,
        String model,
        String systemPrompt,
        String userPrompt,
        LlmOptions options,
        String profile,
        Long chatId,
        Set<String> filters
    ){
        return userCall(user, path, model, systemPrompt, userPrompt, options,
                profile, chatId, filters, List.of());
    }

    public Flux<LlmResponse> userCall(
        String user,
        String path,
        String model,
        String systemPrompt,
        String userPrompt,
        LlmOptions options,
        String profile,
        Long chatId,
        Set<String> filters,
        List<MultipartFile> files
    ){
        String[] providerParts = splitPath(path);
        String format = providerParts[0];
        String provider = providerParts[1];

        options = initOptions(options, model);
        modelCapabilityService.validate(path, model, files.stream().map(this::modality).toList());

        List<ToolCallback> tools = mcpRuntimeService.getToolsForProfile(user, profile);
        Long userId = userService.findIdByEmail(user);
        Long profileSettingsId = profile == null
                ? null
                : profileSettingsService.findByUserAndName(userId, profile).getId();
        
        userPrompt = createContext(user, profile, chatId, filters)
                + "<Current-Question>"
                + userPrompt;

        return llmFactory.create(format)
                .call(provider, createSystemPrompt(userId, profileSettingsId, systemPrompt),
                        userPrompt, options, null, tools, toMedia(files), files);
    }

    public String createSystemPrompt(Long userId, Long profileSettingsId, String systemPrompt) {
        try {
            return objectMapper.writeValueAsString(new SystemPrompt(
                    new UserData(userId, profileSettingsId),
                    systemPrompt));
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Unable to create system prompt", exception);
        }
    }

    public static SystemPrompt splitSystemPrompt(String systemPrompt) {
        try {
            return new ObjectMapper().readValue(systemPrompt, SystemPrompt.class);
        } catch (JsonProcessingException | IllegalArgumentException exception) {
            throw new IllegalArgumentException("Invalid system prompt JSON", exception);
        }
    }

    public record SystemPrompt(
            @JsonProperty("user-data") UserData userData,
            @JsonProperty("user-custom-system-prompt") String userCustomSystemPrompt) {
    }

    public record UserData(
            Long userId,
            Long profileSettingsId) {
    }

    private String createContext(String userEmail,String profile, Long chatId, Set<String> filters){

        if (filters == null || !filters.contains("full-chat")) {
            return "";
        }
        if (profile == null || chatId == null) {
            throw new IllegalArgumentException(
                    "profile and chatId are required when using the full-chat filter");
        }

        Long userId = userService.findIdByEmail(userEmail);
        Long profileSettingId = profileSettingsService
                .findByUserAndName(userId, profile)
                .getId();

        return chatService.getHistory(
                userId,
                profileSettingId,
                userEmail + "-" + chatId);
    }

    private String[] splitPath(String path){
        return  path.split("/", 2);
    }

    private LlmOptions initOptions(LlmOptions options, String model){

        if(options != null){
            options.setModel(model);
        }else{
            LlmOptions defaultOptions = new LlmOptions();
            defaultOptions.setModel(model);
            options = defaultOptions;
        }

        return options;
    }

    private List<Media> toMedia(List<MultipartFile> files) {
        List<Media> media = new ArrayList<>();
        for (MultipartFile file : files) {
            try {
                String contentType = file.getContentType();
                if (contentType == null || contentType.isBlank()) {
                    throw new IllegalArgumentException("Attachment content type is missing");
                }
                ByteArrayResource resource = new ByteArrayResource(file.getBytes()) {
                    @Override
                    public String getFilename() {
                        return file.getOriginalFilename();
                    }
                };
                media.add(new Media(MediaType.parseMediaType(contentType), resource));
            } catch (Exception exception) {
                throw new IllegalArgumentException("Unable to read attachment", exception);
            }
        }
        return media;
    }

    private String modality(MultipartFile file) {
        String contentType = file.getContentType();
        if (contentType == null) return "file";
        String type = contentType.toLowerCase(Locale.ROOT);
        if (type.startsWith("image/")) return "image";
        if (type.startsWith("audio/")) return "audio";
        if (type.startsWith("video/")) return "video";
        return "file";
    }
}
