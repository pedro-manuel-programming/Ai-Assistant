package com.example.harnness.Models.Llm.Security;

import java.util.List;
import java.util.ArrayList;
import java.util.Map;

import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.ToolDefinition;
import org.springframework.ai.tool.metadata.ToolMetadata;
import org.springframework.stereotype.Service;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import com.example.harnness.Models.Llm.LlmService;
import com.example.harnness.Tools.Mcp.McpToolNameParser;
import com.example.harnness.Tools.Mcp.McpStorage.McpService;
import com.example.harnness.Tools.Mcp.McpStorage.Tools.McpTool;
import com.example.harnness.Tools.Mcp.McpStorage.Tools.McpToolService;
import com.example.harnness.User.UserService;

import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor 
@Service 
public class Guardrails {

    private final McpToolService mcpToolService;
    private final McpService mcpService;

    private final UserService userService;
    private final ObjectMapper objectMapper;

    public List<ToolCallback> wrapTools(List<ToolCallback> tools, String systemPrompt) {
        if (tools == null || tools.isEmpty()) {
            return List.of();
        }
        LlmService.SystemPrompt parsedPrompt = LlmService.splitSystemPrompt(systemPrompt);
        List<ToolCallback> wrapped = new ArrayList<>();
        for (ToolCallback tool : tools) {
            if (tool.getToolDefinition().name().startsWith("native_")) {
                wrapped.add(tool);
                continue;
            }
            wrapped.add(new PermissionToolCallback(
                    tool,
                    parsedPrompt.userData().userId(),
                    parsedPrompt.userData().profileSettingsId()));
        }
        return wrapped;
    }

    private final class PermissionToolCallback implements ToolCallback {
        private final ToolCallback delegate;
        private final Long userId;
        private final Long profileId;

        private PermissionToolCallback(ToolCallback delegate, Long userId, Long profileId) {
            this.delegate = delegate;
            this.userId = userId;
            this.profileId = profileId;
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
            authorize();
            return delegate.call(input);
        }

        @Override
        public String call(String input, ToolContext context) {
            authorize();
            return delegate.call(input, context);
        }

        private void authorize() {
            if (getToolDefinition().name().startsWith("native_")) return;
            McpToolNameParser.Parts parts = McpToolNameParser.split(getToolDefinition().name());
            Long mcpId = mcpService.findByName(
                    userId,
                    profileId,
                    parts.mcpName()).getId();
            McpTool tool = mcpToolService.findByName(mcpId, parts.toolName());
            switch (tool.getPermission()) {
                case ASK -> askForToolPermission(userId, parts.toolName());
                case ALLOW_ALWAYS -> { }
                case DECISION_MODEL -> throw new IllegalStateException("Decision-model permission is not implemented: " + parts.toolName());
                case DENY -> throw new IllegalStateException("Tool execution denied: " + parts.mcpName() + " " + parts.toolName());
            }
        }
    }

    public void preExecutionInstructions(
            ChatResponse chatResponse,
            LlmService.SystemPrompt systemPrompt) {

        AssistantMessage assistantMessage = chatResponse.getResult().getOutput();

        assistantMessage.getToolCalls().forEach(toolCall -> {

            if (toolCall.name().startsWith("native_")) return;

            McpToolNameParser.Parts parts = McpToolNameParser.split(toolCall.name());
            Long userId = systemPrompt.userData().userId();
            Long profileId = systemPrompt.userData().profileSettingsId();

            Long mcpId = mcpService.findByName(userId, profileId, parts.mcpName()).getId();

            McpTool mcpTool = mcpToolService.findByName(mcpId, parts.toolName());

            switch (mcpTool.getPermission()) {
                case ASK:
                    askForToolPermission(userId, parts.toolName());
                    break;

                case ALLOW_ALWAYS:
                    break;

                case DECISION_MODEL:
                    break;
                
                case DENY:
                    throw new IllegalStateException(
                            "Tool execution denied: " + parts.mcpName() + " " + parts.toolName());
            }
        });
    }

    private void askForToolPermission(Long userId, String toolName) {
        String notification = createPermissionNotification(toolName);
        Long notificationId = userService.sendNotification(userId, notification);
        String solution = userService.waitForNotification(userId, notificationId);

        if (!"allow".equalsIgnoreCase(solution == null ? null : solution.trim())) {
            throw new IllegalStateException("Tool execution was not allowed: " + toolName);
        }
    }

    private String createPermissionNotification(String toolName) {
        Map<String, Object> notification = Map.of(
                "type", "question-options",
                "message", "Tool " + toolName + " needs execution. Allow it?",
                "options", List.of("allow", "not allow"));

        try {
            return objectMapper.writeValueAsString(notification);
        } catch (JacksonException exception) {
            throw new IllegalStateException("Unable to create tool permission notification", exception);
        }
    }

}
