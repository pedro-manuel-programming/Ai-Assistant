package com.example.harnness.Tools.Native;

import com.example.harnness.Files.FileStorageService;
import com.example.harnness.Models.Llm.ToolResultStore;
import com.example.harnness.Tools.Mcp.McpAppContext;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.ai.tool.function.FunctionToolCallback;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
class RetrievalTools {
    private final FileStorageService fileStorageService;

    ToolCallback readMcpApp(McpAppContext appContext) {
        return FunctionToolCallback.builder(
                        "native_read_mcp_app", (McpAppFileRequest request) -> readMcpApp(request, appContext))
                .description(
                        "Read MCP App metadata stored in the current lab. Use the fileName from an MCP App fileReference only when the app metadata is needed to answer the user.")
                .inputType(McpAppFileRequest.class)
                .build();
    }

    private String readMcpApp(McpAppFileRequest request, McpAppContext appContext) {
        if (appContext == null
                || request == null
                || request.fileName() == null
                || request.fileName().isBlank()) {
            throw new IllegalArgumentException("An MCP App fileName is required");
        }
        try {
            return fileStorageService
                    .load(appContext.userId(), appContext.labId(), request.fileName())
                    .getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException exception) {
            throw new IllegalArgumentException("Unable to read MCP App metadata", exception);
        }
    }

    ToolCallback toolResult(ToolResultStore resultStore, CommandTools commands, CommandTools.Owner owner) {
        return FunctionToolCallback.builder("native_get_tool_result", (ToolResultRequest request) -> {
                    if (request.resultId() == null) return getToolResult(resultStore, request);
                    var page = new CommandTools.Output(
                            request.resultId(), request.stream(), request.cursor(), request.maxCharacters());
                    return CommandTools.respond(() -> commands.output(owner, page, true));
                })
                .description(
                        "Use id for an exact compacted tool-result-reference, or resultId for completed command output (one hour). "
                                + CommandTools.PAGE_HELP)
                .inputType(ToolResultRequest.class)
                .build();
    }

    private String getToolResult(ToolResultStore resultStore, ToolResultRequest request) {
        if (request == null || request.id() == null || request.id().isBlank()) {
            throw new IllegalArgumentException("A tool result reference ID is required");
        }
        String result = resultStore.get(request.id());
        if (result == null) {
            log.warn("Tool result reference miss id={}", request.id());
            throw new IllegalArgumentException("Tool result reference not found or expired");
        }
        log.info("Tool result reference hit id={} characters={}", request.id(), result.length());
        return result;
    }

    public record McpAppFileRequest(String fileName) {}

    public record ToolResultRequest(
            @ToolParam(required = false) String id,
            @ToolParam(required = false) String resultId,
            @ToolParam(required = false) String stream,
            @ToolParam(required = false) String cursor,
            @ToolParam(required = false) Integer maxCharacters) {}
}
