package com.example.harnness.Tools.Mcp;

import java.util.concurrent.atomic.AtomicReference;

import com.example.harnness.Models.Llm.Contracts.McpAppDto;

public class McpAppContext {
    private final AtomicReference<McpAppDto> app = new AtomicReference<>();
    private final String user;
    private final Long labId;

    public McpAppContext(String user, Long labId) {
        this.user = user;
        this.labId = labId;
    }

    public void set(McpAppDto value, String mcpName, String toolName, String toolInput, String toolResult) {
        app.set(new McpAppDto(
                user,
                labId,
                mcpName,
                toolName,
                value.resourceUri(),
                value.mimeType(),
                value.content(),
                toolInput,
                toolResult,
                value.metadata()));
    }

    public McpAppDto take() {
        return app.getAndSet(null);
    }
}
