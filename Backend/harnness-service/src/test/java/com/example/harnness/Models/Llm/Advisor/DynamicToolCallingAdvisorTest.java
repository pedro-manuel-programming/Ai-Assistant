package com.example.harnness.Models.Llm.Advisor;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.harnness.Models.Llm.DynamicToolSession;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.tool.ToolCallingChatOptions;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.function.FunctionToolCallback;
import reactor.core.publisher.Flux;

class DynamicToolCallingAdvisorTest {

    @Test
    void loadedToolIsAvailableOnTheNextStreamIteration() {
        AtomicInteger searchCalls = new AtomicInteger();
        ToolCallback search = FunctionToolCallback.builder("demo__search", (Void ignored) -> {
                    searchCalls.incrementAndGet();
                    return "search result";
                })
                .description("Search demo data")
                .inputType(Void.class)
                .build();
        DynamicToolSession session = new DynamicToolSession(List.of(search));
        ToolCallback load = FunctionToolCallback.builder("native_load_tools", (LoadRequest request) -> {
                    session.load(request.toolNames());
                    return "Tools loaded and ready to use on the next model step.";
                })
                .description("Load tools")
                .inputType(LoadRequest.class)
                .build();
        session.setAlwaysPresent(List.of(load));

        List<List<String>> advertisedTools = new ArrayList<>();
        AtomicInteger iteration = new AtomicInteger();
        ChatModel model = new ChatModel() {
            @Override
            public org.springframework.ai.chat.prompt.ChatOptions getDefaultOptions() {
                return ToolCallingChatOptions.builder().build();
            }

            @Override
            public org.springframework.ai.chat.prompt.ChatOptions getOptions() {
                return ToolCallingChatOptions.builder().build();
            }

            @Override
            public ChatResponse call(Prompt prompt) {
                return response(prompt);
            }

            @Override
            public Flux<ChatResponse> stream(Prompt prompt) {
                return Flux.just(response(prompt));
            }

            private ChatResponse response(Prompt prompt) {
                ToolCallingChatOptions options = (ToolCallingChatOptions) prompt.getOptions();
                advertisedTools.add(options.getToolCallbacks().stream()
                        .map(tool -> tool.getToolDefinition().name())
                        .toList());
                return switch (iteration.getAndIncrement()) {
                    case 0 -> toolCall("load-1", "native_load_tools", "{\"toolNames\":[\"demo__search\"]}");
                    case 1 -> toolCall("search-1", "demo__search", "{}");
                    default -> new ChatResponse(List.of(new Generation(new AssistantMessage("done"))));
                };
            }
        };

        List<ChatResponse> responses = ChatClient.builder(model)
                .build()
                .prompt()
                .user("Find demo data")
                .options(ToolCallingChatOptions.builder().toolCallbacks(session.snapshot()))
                .advisors(new DynamicToolCallingAdvisor(session))
                .stream()
                .chatResponse()
                .collectList()
                .block();

        assertThat(advertisedTools).hasSize(3);
        assertThat(advertisedTools.get(0)).containsExactly("native_load_tools");
        assertThat(advertisedTools.get(1)).containsExactly("native_load_tools", "demo__search");
        assertThat(searchCalls).hasValue(1);
        assertThat(responses).isNotEmpty();
        assertThat(responses.get(responses.size() - 1).getResult().getOutput().getText())
                .isEqualTo("done");
    }

    private ChatResponse toolCall(String id, String name, String arguments) {
        return new ChatResponse(List.of(new Generation(AssistantMessage.builder()
                .toolCalls(List.of(new AssistantMessage.ToolCall(id, "function", name, arguments)))
                .build())));
    }

    private record LoadRequest(List<String> toolNames) {}
}
