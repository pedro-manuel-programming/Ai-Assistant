package com.example.harnness.Tools.Native;

import java.util.Base64;
import java.util.List;
import java.util.UUID;

import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.function.FunctionToolCallback;
import org.springframework.stereotype.Service;

import com.example.harnness.Files.FileDto;
import com.example.harnness.Files.FileStorageService;
import com.example.harnness.Models.Images.ImageService;
import com.example.harnness.Models.Llm.Contracts.LlmMediaDto;
import com.example.harnness.Models.Llm.Contracts.LlmOptions;
import com.example.harnness.Models.Llm.Contracts.LlmResponse;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class LlmExtender {

    private final ImageService imageService;
    private final FileStorageService fileStorageService;
    private final ObjectMapper objectMapper;
    private final NativeToolService nativeToolService;

    public ToolCallback imageGenerationTool(Long userId, Long profileSettingsId) {
        return FunctionToolCallback.builder("native_generate_image",
                        (ImageRequest request) -> generateImage(userId, profileSettingsId, request))
                .description("Generate an image for the user. Use the requested model, or use model 'default' to use the lab's configured default model. Return the generated resource URL.")
                .inputType(ImageRequest.class)
                .build();
    }

    public ToolCallback imageModelsTool() {
        return FunctionToolCallback.builder("native_list_image_models", (Void ignored) -> listImageModels())
                .description("List the available image generation models and their IDs.")
                .inputType(Void.class)
                .build();
    }

    private String listImageModels() {
        try {
            return objectMapper.writeValueAsString(imageService.listModels("open-ai/open_router"));
        } catch (JacksonException exception) {
            throw new IllegalStateException("Unable to serialize image models", exception);
        }
    }

    public List<NativeToolDto> listTools(Long userId, Long profileSettingsId) {
        return List.of(imageGenerationTool(userId, profileSettingsId).getToolDefinition())
                .stream()
                .map(definition -> new NativeToolDto(definition.name(), definition.description()))
                .toList();
    }

    private String generateImage(Long userId, Long profileSettingsId, ImageRequest request) {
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
        LlmResponse response = imageService.generate(
                        "open-ai/open_router",
                        request.prompt(),
                        options,
                        List.of())
                .collectList()
                .blockOptional()
                .orElse(List.of())
                .stream()
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Image generation returned no response"));

        List<LlmMediaDto> media = response.getMedia().stream()
                .map(item -> persist(userId, profileSettingsId, item))
                .toList();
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

    public record ImageRequest(String prompt, String model) {
    }
}
