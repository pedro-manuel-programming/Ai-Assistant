package com.example.harnness.Models.Llm.Advisor;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.harnness.Models.Llm.Security.Guardrails;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.ToolDefinition;
import reactor.core.publisher.Flux;

class MainAdvisorIntegrationTest {

    @Test
    void deniedToolCallNeverInvokesTheToolCallback() {
        Guardrails guardrails = mock(Guardrails.class);
        RuntimeException denied = new RuntimeException("Tool execution denied");
        doThrow(denied).when(guardrails).preExecutionInstructions(any(ChatResponse.class), isNull());

        ToolCallback tool = mock(ToolCallback.class);
        ToolDefinition definition = ToolDefinition.builder()
                .name("demo__dangerous_tool")
                .description("A tool with a side effect")
                .inputSchema("{}")
                .build();
        when(tool.getToolDefinition()).thenReturn(definition);

        ChatResponse toolCallResponse = new ChatResponse(java.util.List.of(new Generation(AssistantMessage.builder()
                .toolCalls(java.util.List.of(
                        new AssistantMessage.ToolCall("call-1", "function", "demo__dangerous_tool", "{}")))
                .build())));

        ChatModel model = new ChatModel() {
            @Override
            public ChatResponse call(Prompt prompt) {
                return toolCallResponse;
            }

            @Override
            public Flux<ChatResponse> stream(Prompt prompt) {
                return Flux.just(toolCallResponse);
            }
        };

        ChatClient client = ChatClient.builder(model).build();

        assertThrows(
                RuntimeException.class,
                () ->
                        client
                                .prompt()
                                .user("execute the tool")
                                .toolCallbacks(tool)
                                .advisors(new MainAdvisor(guardrails))
                                .stream()
                                .chatResponse()
                                .blockLast());

        verify(tool, never()).call(any(String.class));
    }
}
