package com.example.harnness.Tools.Mcp;

import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.definition.ToolDefinition;
import org.springframework.ai.tool.metadata.ToolMetadata;

public class McpAppToolCallback implements ToolCallback {
    private final ToolCallback delegate;
    private final String user;
    private final McpPool pool;
    private final McpAppContext context;

    public McpAppToolCallback(
            ToolCallback delegate,
            String user,
            McpPool pool,
            McpAppContext context) {
        this.delegate = delegate;
        this.user = user;
        this.pool = pool;
        this.context = context;
    }

    @Override
    public ToolDefinition getToolDefinition() {
        return delegate.getToolDefinition();
    }

    @Override
    public ToolMetadata getToolMetadata() {
        return delegate.getToolMetadata();
    }

    @Override
    public String call(String input) {
        String result = delegate.call(input);
        captureApp(input, result);
        return result;
    }

    @Override
    public String call(String input, ToolContext toolContext) {
        String result = delegate.call(input, toolContext);
        captureApp(input, result);
        return result;
    }

    private void captureApp(String input, String result) {
        try {
            pool.readAppForTool(user, getToolDefinition().name()).ifPresent(app -> {
                McpToolNameParser.Parts parts = McpToolNameParser.split(getToolDefinition().name());
                context.set(app, parts.mcpName(), parts.toolName(), input, result);
            });
        } catch (RuntimeException ignored) {
            // App loading must not turn a successful MCP tool call into a failed chat response.
        }
    }
}
