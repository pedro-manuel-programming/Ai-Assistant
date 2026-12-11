package com.example.harnness.Models.Llm.Security;

import java.util.List;
import java.util.Map;

import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.stereotype.Service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

import com.example.harnness.ProfileSettings.Mcp.McpService;
import com.example.harnness.ProfileSettings.Mcp.Tools.McpTool;
import com.example.harnness.ProfileSettings.Mcp.Tools.McpToolService;
import com.example.harnness.Models.Llm.LlmService;
import com.example.harnness.Tools.Mcp.McpToolNameParser;
import com.example.harnness.User.UserService;

import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor 
@Service 
public class Guardrails {

    private final McpToolService mcpToolService;
    private final McpService mcpService;

    private final UserService userService;
    private final ObjectMapper objectMapper;

    public void preExecutionInstructions(
            ChatResponse chatResponse,
            LlmService.SystemPrompt systemPrompt) {

        AssistantMessage assistantMessage = chatResponse.getResult().getOutput();

        assistantMessage.getToolCalls().forEach(toolCall -> {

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
                            "Tool execution denied: " + parts.mcpName() + "__" + parts.toolName());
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
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Unable to create tool permission notification", exception);
        }
    }

}
