package com.example.harnness.Tools.Mcp;

import com.example.harnness.Files.FileDto;
import com.example.harnness.Files.FileStorageService;
import com.example.harnness.Models.Llm.Contracts.LlmMediaDto;
import com.example.harnness.Models.Llm.Contracts.McpAppDto;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

public class McpAppContext {
    private final List<McpAppDto> apps = new ArrayList<>();
    private final List<LlmMediaDto> media = new ArrayList<>();
    private final String user;
    private final Long userId;
    private final Long labId;
    private final FileStorageService fileStorageService;
    private final ObjectMapper objectMapper;

    public McpAppContext(
            String user, Long userId, Long labId, FileStorageService fileStorageService, ObjectMapper objectMapper) {
        this.user = user;
        this.userId = userId;
        this.labId = labId;
        this.fileStorageService = fileStorageService;
        this.objectMapper = objectMapper;
    }

    public void set(McpAppDto value, String mcpName, String toolName, String toolInput, String toolResult) {
        McpAppDto stored = store(value, mcpName, toolName, toolInput, toolResult);
        synchronized (apps) {
            apps.add(stored);
        }
    }

    public void addMedia(List<LlmMediaDto> values) {
        if (values == null || values.isEmpty()) return;
        synchronized (media) {
            media.addAll(values);
        }
    }

    public List<LlmMediaDto> takeMedia() {
        synchronized (media) {
            if (media.isEmpty()) return List.of();
            List<LlmMediaDto> pending = new ArrayList<>(media);
            media.clear();
            return List.copyOf(pending);
        }
    }

    private McpAppDto store(McpAppDto value, String mcpName, String toolName, String toolInput, String toolResult) {
        var metadata = new HashMap<String, Object>();
        if (value.metadata() != null) metadata.putAll(value.metadata());
        if (value.content() != null && !value.content().isBlank() && user != null && labId != null) {
            try {
                McpAppDto payload = new McpAppDto(
                        user,
                        labId,
                        mcpName,
                        toolName,
                        value.resourceUri(),
                        value.mimeType(),
                        value.content(),
                        toolInput,
                        toolResult,
                        value.metadata());
                FileDto file = fileStorageService.storeGenerated(
                        userId(),
                        labId,
                        "mcp-app-" + java.util.UUID.randomUUID() + ".json",
                        "application/json",
                        objectMapper.writeValueAsBytes(payload));
                metadata.put("fileName", file.name());
                metadata.put("fileReference", "lab-file:" + file.name());
            } catch (JacksonException exception) {
                throw new IllegalStateException("Unable to store MCP App metadata", exception);
            }
        }
        return new McpAppDto(
                user,
                labId,
                mcpName,
                toolName,
                value.resourceUri(),
                value.mimeType(),
                value.content(),
                toolInput,
                toolResult,
                metadata);
    }

    public Long userId() {
        return userId;
    }

    public Long labId() {
        return labId;
    }

    public McpAppDto take() {
        List<McpAppDto> pending = takeAll();
        return pending.isEmpty() ? null : pending.get(0);
    }

    public List<McpAppDto> takeAll() {
        synchronized (apps) {
            if (apps.isEmpty()) return List.of();
            List<McpAppDto> pending = new ArrayList<>(apps);
            apps.clear();
            return List.copyOf(pending);
        }
    }
}
