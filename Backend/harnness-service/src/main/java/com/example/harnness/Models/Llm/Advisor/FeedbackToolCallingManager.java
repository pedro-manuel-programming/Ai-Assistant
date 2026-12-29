package com.example.harnness.Models.Llm.Advisor;

import java.util.ArrayList;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallDecisions;
import org.springframework.ai.model.tool.ToolCallingChatOptions;
import org.springframework.ai.model.tool.ToolCallingManager;
import org.springframework.ai.model.tool.ToolExecutionResult;
import org.springframework.ai.tool.definition.ToolDefinition;

/** Converts tool failures into model-visible feedback so a request can recover. */
@Slf4j
public class FeedbackToolCallingManager implements ToolCallingManager {

    private final ToolCallingManager delegate = ToolCallingManager.builder().build();

    @Override
    public List<ToolDefinition> resolveToolDefinitions(ToolCallingChatOptions options) {
        return delegate.resolveToolDefinitions(options);
    }

    @Override
    public ToolExecutionResult executeToolCalls(Prompt prompt, ChatResponse response) {
        return executeWithFeedback(prompt, response, null);
    }

    @Override
    public ToolExecutionResult executeToolCalls(Prompt prompt, ChatResponse response, ToolCallDecisions decisions) {
        return executeWithFeedback(prompt, response, decisions);
    }

    private ToolExecutionResult executeWithFeedback(Prompt prompt, ChatResponse response, ToolCallDecisions decisions) {
        try {
            return decisions == null
                    ? delegate.executeToolCalls(prompt, response)
                    : delegate.executeToolCalls(prompt, response, decisions);
        } catch (RuntimeException exception) {
            String reason =
                    exception.getMessage() == null ? exception.getClass().getSimpleName() : exception.getMessage();
            log.warn(
                    "Tool execution failed; returning model feedback: {}",
                    exception.getClass().getSimpleName());
            return feedback(prompt, response, reason);
        }
    }

    private ToolExecutionResult feedback(Prompt prompt, ChatResponse response, String reason) {
        AssistantMessage assistant =
                response.getResult() == null ? null : response.getResult().getOutput();
        if (assistant == null || assistant.getToolCalls().isEmpty()) {
            return ToolExecutionResult.builder()
                    .conversationHistory(prompt.getInstructions())
                    .build();
        }

        List<ToolResponseMessage.ToolResponse> responses = assistant.getToolCalls().stream()
                .map(toolCall -> new ToolResponseMessage.ToolResponse(
                        toolCall.id(),
                        toolCall.name(),
                        "Tool execution failed. Do not stop the request. "
                                + "Check the available tools and retry with an exposed tool or continue without it. "
                                + "Failure: " + reason))
                .toList();
        List<Message> history = new ArrayList<>(prompt.getInstructions());
        history.add(assistant);
        history.add(ToolResponseMessage.builder().responses(responses).build());
        return ToolExecutionResult.builder().conversationHistory(history).build();
    }
}
