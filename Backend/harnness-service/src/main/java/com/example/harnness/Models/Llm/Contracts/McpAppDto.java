package com.example.harnness.Models.Llm.Contracts;

import java.util.Map;

public record McpAppDto(
        String user,
        Long labId,
        String mcpName,
        String toolName,
        String resourceUri,
        String mimeType,
        String content,
        String toolInput,
        String toolResult,
        Map<String, Object> metadata) {
}
