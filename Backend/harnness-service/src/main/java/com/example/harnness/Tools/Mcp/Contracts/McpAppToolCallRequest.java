package com.example.harnness.Tools.Mcp.Contracts;

import java.util.Map;

import com.fasterxml.jackson.annotation.JsonProperty;

public record McpAppToolCallRequest(
        String user,
        @JsonProperty("lab_id") Long labId,
        String mcpName,
        String toolName,
        Map<String, Object> arguments) {
}
