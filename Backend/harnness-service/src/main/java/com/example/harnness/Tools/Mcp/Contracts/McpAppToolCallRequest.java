package com.example.harnness.Tools.Mcp.Contracts;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.Map;

public record McpAppToolCallRequest(
        String user,
        @JsonProperty("lab_id") Long labId,
        String mcpName,
        String toolName,
        Map<String, Object> arguments) {}
