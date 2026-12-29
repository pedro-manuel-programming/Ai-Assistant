package com.example.harnness.Tools.Native;

import com.example.harnness.Files.FileDto;
import com.example.harnness.Files.FileStorageService;
import com.example.harnness.Models.Images.ImageService;
import com.example.harnness.Models.Llm.Contracts.LlmMediaDto;
import com.example.harnness.Models.Llm.Contracts.LlmOptions;
import com.example.harnness.Models.Llm.Contracts.LlmResponse;
import com.example.harnness.Tools.Mcp.McpAppContext;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.content.Media;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.function.FunctionToolCallback;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

@Component
@RequiredArgsConstructor
@Slf4j
class ImageGenerationTools {
    private final ImageService imageService;
    private final FileStorageService fileStorageService;
    private final ObjectMapper objectMapper;
    private final NativeToolService nativeToolService;

    ToolCallback imageGenerationTool(Long userId, Long profileSettingsId, McpAppContext appContext) {
        return FunctionToolCallback.builder(
                        "native_generate_image",
                        (ImageRequest request) -> generateImage(userId, profileSettingsId, request, appContext))
                .description(
                        "Generate an image for the user. For image-to-image editing, provide the exact stored image URLs in imageUrls. Use URLs from Uploaded-Media or chat history; historical images are not automatically sent to this tool. Use the requested model, or use model 'default' to use the lab's configured default model. Return the generated resource URL.")
                .inputType(ImageRequest.class)
                .build();
    }

    ToolCallback imageModelsTool(Long userId) {
        return FunctionToolCallback.builder("native_list_image_models", (Void ignored) -> listImageModels(userId))
                .description("List the available image generation models and their IDs.")
                .inputType(Void.class)
                .build();
    }

    private String listImageModels(Long userId) {
        try {
            return objectMapper.writeValueAsString(imageService.listModels("open-ai/open_router", userId));
        } catch (JacksonException exception) {
            throw new IllegalStateException("Unable to serialize image models", exception);
        }
    }

    private String generateImage(Long userId, Long profileSettingsId, ImageRequest request, McpAppContext appContext) {
        if (request == null || request.prompt() == null || request.prompt().isBlank()) {
            throw new IllegalArgumentException("An image prompt is required");
        }
        String model = request.model();
        if (model == null || model.isBlank() || "default".equalsIgnoreCase(model)) {
            model = nativeToolService.defaultModel(profileSettingsId, "native_generate_image");
        }

        LlmOptions options = new LlmOptions();
        options.setModel(model);
        options.setOutputModalities(List.of("image"));
        LlmResponse response = imageService
                .generate(
                        "open-ai/open_router",
                        request.prompt(),
                        options,
                        toImageMedia(userId, profileSettingsId, request.imageUrls()),
                        userId)
                .collectList()
                .blockOptional()
                .orElse(List.of())
                .stream()
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Image generation returned no response"));

        List<LlmMediaDto> media = response.getMedia().stream()
                .map(item -> persist(userId, profileSettingsId, item))
                .toList();
        if (appContext != null) appContext.addMedia(media);
        try {
            return objectMapper.writeValueAsString(media);
        } catch (JacksonException exception) {
            throw new IllegalStateException("Unable to serialize generated image resources", exception);
        }
    }

    private LlmMediaDto persist(Long userId, Long profileSettingsId, LlmMediaDto media) {
        if (media.getData() == null || !media.getData().startsWith("data:")) return media;
        int separator = media.getData().indexOf(',');
        String header = media.getData().substring(5, separator);
        String contentType = header.split(";", 2)[0];
        byte[] data = Base64.getDecoder().decode(media.getData().substring(separator + 1));
        String extension = contentType.substring(contentType.indexOf('/') + 1).replaceAll("[^a-zA-Z0-9]", "");
        FileDto file = fileStorageService.storeGenerated(
                userId,
                profileSettingsId,
                "native-generated-" + UUID.randomUUID().toString().substring(0, 8) + "." + extension,
                contentType,
                data);
        return new LlmMediaDto(contentType, null, file.downloaderUrl(), file.name());
    }

    private List<Media> toImageMedia(Long userId, Long profileSettingsId, List<String> imageUrls) {
        if (imageUrls == null || imageUrls.isEmpty()) return List.of();
        List<Media> media = new ArrayList<>();
        for (String imageUrl : imageUrls) {
            if (imageUrl == null || imageUrl.isBlank()) continue;
            try {
                URI uri = URI.create(imageUrl);
                String path = uri.getPath();
                String marker = "/users/" + userId + "/profile-settings/" + profileSettingsId + "/files/";
                if (path != null && path.contains(marker)) {
                    String name = URLDecoder.decode(path.substring(path.lastIndexOf('/') + 1), StandardCharsets.UTF_8);
                    String contentType = fileStorageService.contentType(userId, profileSettingsId, name);
                    byte[] bytes = fileStorageService
                            .load(userId, profileSettingsId, name)
                            .getInputStream()
                            .readAllBytes();
                    MediaType mediaType = MediaType.parseMediaType(contentType);
                    media.add(new Media(mediaType, new ByteArrayResource(bytes) {
                        @Override
                        public String getFilename() {
                            return name;
                        }
                    }));
                } else if (uri.isAbsolute()) {
                    media.add(new Media(MediaType.IMAGE_JPEG, uri));
                }
            } catch (Exception exception) {
                log.warn("Unable to load image input: {}", exception.getClass().getSimpleName());
            }
        }
        return media;
    }

    public record ImageRequest(String prompt, String model, List<String> imageUrls) {
        public ImageRequest {
            imageUrls = imageUrls == null ? List.of() : List.copyOf(imageUrls);
        }
    }
}
