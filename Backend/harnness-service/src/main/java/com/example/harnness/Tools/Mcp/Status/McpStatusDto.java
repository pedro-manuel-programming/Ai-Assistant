package com.example.harnness.Tools.Mcp.Status;

import java.time.Instant;

import lombok.AllArgsConstructor;
import lombok.Getter;

import com.example.harnness.Tools.Mcp.Status.McpRuntimeStatus;

@Getter
@AllArgsConstructor
public class McpStatusDto {
    private Long mcpId;
    private String name;
    private McpRuntimeStatus status;
    private Instant lastHealthCheck;
    private String lastError;
}
