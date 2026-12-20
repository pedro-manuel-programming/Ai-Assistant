package com.example.harnness.Models.Llm;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.ai.tool.ToolCallback;

import lombok.extern.slf4j.Slf4j;

@Slf4j
public class DynamicToolSession {

    private final String id = UUID.randomUUID().toString().substring(0, 8);
    private final Map<String, ToolCallback> catalog = new LinkedHashMap<>();
    private final Map<String, ToolCallback> loaded = new LinkedHashMap<>();
    private List<ToolCallback> alwaysPresent = List.of();

    public DynamicToolSession(List<ToolCallback> tools) {
        this(tools, List.of());
    }

    public DynamicToolSession(List<ToolCallback> tools, List<ToolCallback> initiallyLoaded) {
        if (tools == null) return;
        for (ToolCallback tool : tools) {
            String name = tool.getToolDefinition().name();
            if (catalog.putIfAbsent(name, tool) != null) {
                throw new IllegalArgumentException("Duplicate tool name: " + name);
            }
        }
        if (initiallyLoaded != null) {
            for (ToolCallback tool : initiallyLoaded) {
                String name = tool.getToolDefinition().name();
                if (!catalog.containsKey(name)) {
                    throw new IllegalArgumentException("Initial tool is not in catalog: " + name);
                }
                loaded.put(name, tool);
            }
        }
        log.info("Dynamic tool session {} created with {} catalog tools", id, catalog.size());
        log.info("Dynamic tool session {} initially loaded tools: {}", id, loaded.keySet());
        log.debug("Dynamic tool session {} catalog: {}", id, catalog.keySet());
    }

    public synchronized void setAlwaysPresent(List<ToolCallback> tools) {
        alwaysPresent = tools == null ? List.of() : List.copyOf(tools);
        log.info("Dynamic tool session {} configured always-present tools: {}", id,
                names(alwaysPresent));
    }

    public synchronized List<ToolCallback> snapshot() {
        Map<String, ToolCallback> tools = new LinkedHashMap<>();
        alwaysPresent.forEach(tool -> tools.put(tool.getToolDefinition().name(), tool));
        loaded.forEach(tools::putIfAbsent);
        return List.copyOf(tools.values());
    }

    public synchronized List<ToolCatalogEntry> list() {
        log.info("Dynamic tool session {} listing {} catalog tools ({} loaded)",
                id, catalog.size(), loaded.size());
        return catalog.values().stream()
                .map(tool -> new ToolCatalogEntry(
                        tool.getToolDefinition().name(),
                        tool.getToolDefinition().description(),
                        loaded.containsKey(tool.getToolDefinition().name())
                                || alwaysPresent.stream().anyMatch(always ->
                                always.getToolDefinition().name().equals(tool.getToolDefinition().name()))))
                .toList();
    }

    public synchronized LoadToolsResult load(List<String> toolNames) {
        if (toolNames == null || toolNames.isEmpty()) {
            throw new IllegalArgumentException("At least one tool name is required");
        }

        List<String> requested = toolNames.stream()
                .map(name -> name == null ? "" : name.trim())
                .filter(name -> !name.isEmpty())
                .distinct()
                .toList();
        if (requested.isEmpty()) {
            throw new IllegalArgumentException("At least one tool name is required");
        }

        List<String> unknown = requested.stream()
                .filter(name -> !catalog.containsKey(name))
                .toList();
        if (!unknown.isEmpty()) {
            log.warn("Dynamic tool session {} rejected unknown tools: {}", id, unknown);
            throw new IllegalArgumentException("Unknown tools: " + String.join(", ", unknown));
        }

        List<String> newlyLoaded = requested.stream()
                .filter(name -> !loaded.containsKey(name))
                .toList();
        requested.forEach(name -> loaded.putIfAbsent(name, catalog.get(name)));
        log.info("Dynamic tool session {} loaded tools: {}; now exposed: {}",
                id, newlyLoaded, names(snapshot()));
        return new LoadToolsResult(requested, "Tools loaded and ready to use on the next model step.");
    }

    public String id() {
        return id;
    }

    private List<String> names(List<ToolCallback> tools) {
        return tools.stream().map(tool -> tool.getToolDefinition().name()).toList();
    }

    public record ToolCatalogEntry(String name, String description, boolean loaded) {}

    public record LoadToolsResult(List<String> toolNames, String message) {}
}
