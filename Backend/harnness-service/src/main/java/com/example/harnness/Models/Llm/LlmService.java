package com.example.harnness.Models.Llm;

import java.util.List;
import java.util.Set;
import java.util.ArrayList;
import java.util.Locale;
import java.util.Base64;
import java.util.UUID;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;

import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.content.Media;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.stereotype.Service;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.annotation.JsonProperty;

import com.example.harnness.Models.Llm.Contracts.LlmOptions;
import com.example.harnness.Models.Llm.Contracts.LlmResponse;
import com.example.harnness.Models.Llm.Contracts.LlmModelDto;
import com.example.harnness.ProfileSettings.ProfileSettingsService;
import com.example.harnness.ProfileSettings.Chat.ChatService;
import com.example.harnness.ProfileSettings.Chat.ChatHistoryDto;
import com.example.harnness.Tools.Mcp.Status.McpRuntimeService;
import com.example.harnness.Tools.Mcp.McpAppContext;
import com.example.harnness.Models.Llm.Contracts.McpAppDto;
import com.example.harnness.User.UserService;
import com.example.harnness.Files.FileDto;
import com.example.harnness.Files.FileStorageService;
import com.example.harnness.Models.Llm.Contracts.LlmMediaDto;
import com.example.harnness.Models.Images.ImageService;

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
    private final FileStorageService fileStorageService;
    private final ImageService imageService;
    private final Optimaizer optimaizer;

    //path = format/provider
    //open-ai/open-router
    public List<LlmModelDto> listModels(String path){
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
        modelCapabilityService.applyOutputDefaults(path, model, options);

        if (isImageRequest(options)) {
            return imageService.generate(path, userPrompt, options, List.of());
        }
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
                profile, chatId, filters, List.of(), null, null);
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
        return userCall(user, path, model, systemPrompt, userPrompt, options,
                 profile, chatId, filters, files, null, null);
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
         List<MultipartFile> files,
         Boolean pruneContext,
         Boolean pruneTools
     ){
        String[] providerParts = splitPath(path);
        String format = providerParts[0];
        String provider = providerParts[1];

        options = initOptions(options, model);
        modelCapabilityService.applyOutputDefaults(path, model, options);
        modelCapabilityService.validate(path, model, files.stream().map(this::modality).toList());

        Long userId = userService.findIdByEmail(user);
        Long profileSettingsId = profile == null
                ? null
                : profileSettingsService.findByUserAndName(userId, profile).getId();
        McpAppContext appContext = new McpAppContext(user, userId, profileSettingsId, fileStorageService, objectMapper);
        List<ToolCallback> tools = modelCapabilityService.supportsTools(path, model)
                ? mcpRuntimeService.getToolsForProfile(user, profile, appContext)
                : List.of();
        boolean shouldPrune = pruneContext != null
                ? pruneContext
                : chatId != null && profileSettingsId != null && Boolean.TRUE.equals(chatService.findByExternalId(
                        userId, profileSettingsId, user + "-" + chatId).getContextDecisionPruning());
        boolean shouldPruneTools = pruneTools != null
                ? pruneTools
                : chatId != null && profileSettingsId != null && Boolean.TRUE.equals(chatService.findByExternalId(
                        userId, profileSettingsId, user + "-" + chatId).getToolDecisionPruning());
        if (shouldPruneTools) {
            String toolDecisionModel = chatId == null ? null : chatService.findByExternalId(
                    userId, profileSettingsId, user + "-" + chatId).getToolDecisionModel();
            tools = optimaizer.toolPruning(userPrompt, toolDecisionModel == null ? "typesafe/jev-1.14" : toolDecisionModel, tools);
        }

        userPrompt = createContext(user, profile, chatId, filters, userPrompt, shouldPrune)
                + "<Current-Question>"
                + userPrompt;

        List<Media> contextMedia = chatId == null || profileSettingsId == null
                ? List.of()
                : toContextMedia(path, model, userId, profileSettingsId,
                        chatService.getMediaContext(userId, profileSettingsId, String.valueOf(chatId)));
        List<Media> requestMedia = new ArrayList<>(contextMedia);
        requestMedia.addAll(toMedia(files));

        if (isImageRequest(options)) {
            return imageService.generate(path, userPrompt, options, requestMedia)
                    .map(item -> persistMedia(item, userId, profileSettingsId));
        }

        Flux<LlmResponse> response = llmFactory.create(format)
                 .call(provider, createSystemPrompt(userId, profileSettingsId, systemPrompt),
                         userPrompt, options, null, tools, requestMedia, files);
        return response.map(item -> withApps(persistMedia(item, userId, profileSettingsId), appContext.takeAll()));
    }

    private LlmResponse withApps(LlmResponse response, List<McpAppDto> apps) {
        if (apps == null || apps.isEmpty()) return response;
        response.setMcp_apps(apps);
        response.setMcp_app(apps.get(0));
        return response;
    }

    public String createSystemPrompt(Long userId, Long profileSettingsId, String systemPrompt) {
        try {
            return objectMapper.writeValueAsString(new SystemPrompt(
                    new UserData(userId, profileSettingsId),
                    systemPrompt));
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
            @JsonProperty("user-custom-system-prompt") String userCustomSystemPrompt) {
    }

    public record UserData(
            Long userId,
            Long profileSettingsId) {
    }

    private String createContext(
            String userEmail,
            String profile,
            Long chatId,
            Set<String> filters,
            String lastUserQuestion,
            Boolean pruneContext) {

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

        try {
            List<ChatHistoryDto> history = Boolean.TRUE.equals(pruneContext)
                    ? optimaizer.contextPruning(userId, profileSettingId,
                            userEmail + "-" + chatId, lastUserQuestion,
                            chatService.findByExternalId(userId, profileSettingId, userEmail + "-" + chatId).getContextDecisionModel() == null
                                    ? "typesafe/jev-1.14"
                                    : chatService.findByExternalId(userId, profileSettingId, userEmail + "-" + chatId).getContextDecisionModel())
                    : chatService.getModelHistory(userId, profileSettingId, userEmail + "-" + chatId);
            return objectMapper.writeValueAsString(history);
        } catch (JacksonException exception) {
            throw new IllegalStateException("Could not serialize model chat context", exception);
        }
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

    private boolean isImageRequest(LlmOptions options) {
        return options.getOutputModalities() != null
                && options.getOutputModalities().stream()
                        .anyMatch(modality -> "image".equalsIgnoreCase(modality));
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

    private List<Media> toContextMedia(
            String path,
            String model,
            Long userId,
            Long profileSettingsId,
            List<LlmMediaDto> references) {
        List<Media> media = new ArrayList<>();
        for (LlmMediaDto reference : references) {
            if (reference.getUrl() == null || reference.getUrl().isBlank()) continue;
            String modality = contextModality(reference.getMediaType());
            if (!modelCapabilityService.supportsInput(path, model, modality)) continue;
            try {
                MediaType mediaType = MediaType.parseMediaType(reference.getMediaType());
                if (isLocalFileUrl(reference.getUrl(), userId, profileSettingsId)) {
                    String name = URLDecoder.decode(
                            URI.create(reference.getUrl()).getPath().substring(
                                    URI.create(reference.getUrl()).getPath().lastIndexOf('/') + 1),
                            StandardCharsets.UTF_8);
                    var resource = fileStorageService.load(userId, profileSettingsId, name);
                    byte[] bytes = resource.getInputStream().readAllBytes();
                    media.add(new Media(mediaType, new ByteArrayResource(bytes) {
                        @Override
                        public String getFilename() {
                            return reference.getName();
                        }
                    }));
                } else {
                    media.add(new Media(mediaType, URI.create(reference.getUrl())));
                }
            } catch (Exception exception) {
                // A stale attachment should not prevent the current request from completing.
            }
        }
        return media;
    }

    private boolean isLocalFileUrl(String url, Long userId, Long profileSettingsId) {
        return url.contains("/users/" + userId + "/profile-settings/" + profileSettingsId + "/files/");
    }

    private String contextModality(String mediaType) {
        if (mediaType == null) return "file";
        String normalized = mediaType.toLowerCase(Locale.ROOT);
        if (normalized.startsWith("image/")) return "image";
        if (normalized.startsWith("audio/")) return "audio";
        if (normalized.startsWith("video/")) return "video";
        return "file";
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

    private LlmResponse persistMedia(LlmResponse response, Long userId, Long profileSettingsId) {
        if (userId == null || profileSettingsId == null || response.getMedia() == null
                || response.getMedia().isEmpty()) return response;

        List<LlmMediaDto> stored = response.getMedia().stream()
                .map(media -> persistMedia(media, userId, profileSettingsId))
                .toList();
        response.setMedia(stored);
        return response;
    }

    private LlmMediaDto persistMedia(LlmMediaDto media, Long userId, Long profileSettingsId) {
        if (media.getData() == null || !media.getData().startsWith("data:")) return media;
        int separator = media.getData().indexOf(',');
        if (separator < 0) return media;
        String header = media.getData().substring(5, separator);
        String contentType = header.split(";", 2)[0];
        try {
            byte[] bytes = Base64.getDecoder().decode(media.getData().substring(separator + 1));
            String extension = contentType.substring(contentType.indexOf('/') + 1).replaceAll("[^a-zA-Z0-9]", "");
            String name = (media.getName() == null ? "generated-file" : media.getName())
                    + "-" + UUID.randomUUID().toString().substring(0, 8) + "." + extension;
            FileDto file = fileStorageService.storeGenerated(userId, profileSettingsId, name, contentType, bytes);
            return new LlmMediaDto(contentType, null, file.downloaderUrl(), file.name());
        } catch (IllegalArgumentException exception) {
            throw new IllegalStateException("Unable to persist generated media", exception);
        }
    }
}
