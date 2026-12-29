package com.example.harnness.Tools.Native;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.function.FunctionToolCallback;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

@Component
@RequiredArgsConstructor
class ComponentTools {
    private final ObjectMapper objectMapper;

    ToolCallback mediaComponent() {
        return FunctionToolCallback.builder(
                        "native_create_media_component",
                        (MediaComponentRequest request) -> createMediaComponent(request))
                .description(
                        "Create the mandatory ARCP component text for one or more images or one video. Use this tool instead of writing ARCP markup manually. For multiple images provide urls; for a single image or video provide url. URLs must be exact and accessible.")
                .inputType(MediaComponentRequest.class)
                .build();
    }

    ToolCallback webComponent() {
        return FunctionToolCallback.builder(
                        "native_create_web_component", (WebComponentRequest request) -> createWebComponent(request))
                .description(
                        "Create the mandatory ARCP React web-component text. Use this tool instead of writing ARCP markup manually. The code must be complete valid React or JavaScript code; React and ReactDOM are provided and external imports are not allowed.")
                .inputType(WebComponentRequest.class)
                .build();
    }

    private String createMediaComponent(MediaComponentRequest request) {
        if (request == null || request.type() == null) {
            throw new IllegalArgumentException("type is required");
        }
        String type = request.type().trim().toLowerCase(Locale.ROOT);
        if (!type.equals("image") && !type.equals("video")) {
            throw new IllegalArgumentException("type must be image or video");
        }
        List<MediaItem> items = request.images() == null
                ? new ArrayList<>()
                : request.images().stream()
                        .filter(item -> item != null
                                && item.url() != null
                                && !item.url().isBlank())
                        .toList();
        if (items.isEmpty()) {
            items = request.urls() == null
                    ? new ArrayList<>()
                    : request.urls().stream()
                            .filter(url -> url != null && !url.isBlank())
                            .map(String::trim)
                            .map(url -> new MediaItem(url, request.title(), request.source()))
                            .collect(java.util.stream.Collectors.toCollection(ArrayList::new));
        }
        if (request.url() != null && !request.url().isBlank())
            items = List.of(new MediaItem(request.url().trim(), request.title(), request.source()));
        if (items.isEmpty()) throw new IllegalArgumentException("url, urls, or images is required");
        if (type.equals("video") && items.size() > 1) throw new IllegalArgumentException("video supports one URL");
        var properties = new LinkedHashMap<String, Object>();
        if (items.size() == 1) {
            properties.put("url", items.get(0).url());
            addMetadata(properties, items.get(0).title(), items.get(0).source());
        } else {
            properties.put(
                    "images",
                    items.stream()
                            .map(item -> {
                                var image = new LinkedHashMap<String, Object>();
                                image.put("url", item.url());
                                addMetadata(image, item.title(), item.source());
                                return image;
                            })
                            .toList());
        }
        return component(type, properties);
    }

    private void addMetadata(LinkedHashMap<String, Object> properties, String title, String source) {
        if (title != null && !title.isBlank()) properties.put("title", title.trim());
        if (source != null && !source.isBlank()) properties.put("source", source.trim());
    }

    private String createWebComponent(WebComponentRequest request) {
        if (request == null || request.code() == null || request.code().isBlank()) {
            throw new IllegalArgumentException("code is required");
        }
        var properties = new LinkedHashMap<String, Object>();
        properties.put("reactOn", request.reactOn() == null || request.reactOn());
        properties.put("jsOn", request.jsOn() == null || request.jsOn());
        properties.put("width", percent(request.width(), 100));
        properties.put("height", percent(request.height(), 60));
        properties.put("code", request.code());
        return component("react", properties);
    }

    private int percent(Integer value, int fallback) {
        int result = value == null ? fallback : value;
        return Math.min(100, Math.max(1, result));
    }

    private String component(String name, Object properties) {
        try {
            return "<arcp componentName=\"" + name + "\">" + objectMapper.writeValueAsString(properties) + "<arcp/>";
        } catch (JacksonException exception) {
            throw new IllegalStateException("Unable to create ARCP component", exception);
        }
    }

    public record MediaComponentRequest(
            String type, String url, List<String> urls, List<MediaItem> images, String title, String source) {}

    public record MediaItem(String url, String title, String source) {}

    public record WebComponentRequest(Boolean reactOn, Boolean jsOn, Integer width, Integer height, String code) {}
}
