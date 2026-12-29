package com.example.harnness.Models.Llm.Advisor;

import com.example.harnness.Models.Llm.DynamicToolSession;
import com.example.harnness.Models.Llm.ToolResultStore;
import com.example.harnness.Tools.Native.CommandTools;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import org.springframework.ai.chat.messages.ToolResponseMessage.ToolResponse;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.model.tool.ToolExecutionResult;

@Slf4j
public class ToolResultCompactingAdvisor extends DynamicToolCallingAdvisor {
    private final ToolResultStore resultStore;
    private final Map<String, String> references = new HashMap<>();
    private List<Message> history = List.of();

    public ToolResultCompactingAdvisor(DynamicToolSession session, ToolResultStore resultStore) {
        super(session);
        this.resultStore = resultStore;
    }

    @Override
    protected List<Message> doGetNextInstructionsForToolCall(
            ChatClientRequest request, ChatClientResponse response, ToolExecutionResult result) {
        return compactAndAppend(result.conversationHistory());
    }

    @Override
    protected List<Message> doGetNextInstructionsForToolCallStream(
            ChatClientRequest request, ChatClientResponse response, ToolExecutionResult result) {
        return compactAndAppend(result.conversationHistory());
    }

    private synchronized List<Message> compactAndAppend(List<Message> current) {
        current = latestToolBlock(current);
        List<Message> next = new ArrayList<>(compact(history));
        boolean hasCompactedHistory = next.stream().anyMatch(this::containsToolResultReference);
        current.stream()
                .filter(ToolResponseMessage.class::isInstance)
                .map(ToolResponseMessage.class::cast)
                .flatMap(message -> message.getResponses().stream())
                .forEach(response ->
                        references.put(response.id(), resultStore.put(response.name(), response.responseData())));
        if (hasCompactedHistory && next.stream().noneMatch(this::isReferenceInstruction)) {
            next.add(new UserMessage(
                    "Earlier tool results were compacted into references. You can retrieve any needed result by calling "
                            + "native_get_tool_result with the exact reference ID shown in the prior tool message. "
                            + "Available reference IDs: " + String.join(", ", references.values())));
        }
        next.addAll(current);
        current.stream()
                .filter(ToolResponseMessage.class::isInstance)
                .map(ToolResponseMessage.class::cast)
                .flatMap(message -> message.getResponses().stream())
                .filter(response -> response.name().startsWith("native_process_")
                        || response.name().equals("native_run_command")
                        || response.name().equals("native_get_tool_result"))
                .map(response -> CommandTools.metadata(response.responseData()))
                .filter(metadata -> !metadata.isBlank())
                .findFirst()
                .ifPresent(metadata -> next.add(new UserMessage(
                        "Harness command metadata is authoritative; preserve these IDs and cursors for the next iteration: "
                                + metadata)));
        if (containsToolResponse(current, "native_get_tool_result")) {
            next.add(
                    new UserMessage(
                            "Use the retrieved data for the original request. Fetch more pages if needed. If retrieval failed or history was dropped, report the limitation rather than guessing."));
        }
        log.debug(
                "Tool result compaction: existingMessages={}, currentMessages={}, nextMessages={}, references={}",
                history.size(),
                current.size(),
                next.size(),
                references.size());
        history = List.copyOf(next);
        return List.copyOf(next);
    }

    private List<Message> latestToolBlock(List<Message> messages) {
        int start = -1;
        for (int index = messages.size() - 1; index >= 0; index--) {
            if (messages.get(index) instanceof AssistantMessage assistant && assistant.hasToolCalls()) {
                start = index;
                break;
            }
        }
        return start < 0 ? messages : List.copyOf(messages.subList(start, messages.size()));
    }

    private List<Message> compact(List<Message> messages) {
        List<Message> compacted = new ArrayList<>();
        for (Message message : messages) {
            if (!(message instanceof ToolResponseMessage toolResponse)) {
                compacted.add(message);
                continue;
            }
            List<ToolResponse> responses = toolResponse.getResponses().stream()
                    .map(response -> new ToolResponse(response.id(), response.name(), reference(response)))
                    .toList();
            compacted.add(ToolResponseMessage.builder()
                    .responses(responses)
                    .metadata(toolResponse.getMetadata())
                    .build());
        }
        return compacted;
    }

    private String reference(ToolResponse response) {
        String hash = references.get(response.id());
        if (hash == null) hash = resultStore.put(response.name(), response.responseData());
        references.put(response.id(), hash);
        return "[tool-result-reference tool=" + response.name() + " id=" + hash + "]";
    }

    private boolean isReferenceInstruction(Message message) {
        return message instanceof UserMessage user
                && user.getText() != null
                && user.getText().startsWith("Earlier tool results were compacted into references.");
    }

    private boolean containsToolResultReference(Message message) {
        return message instanceof ToolResponseMessage toolResponse
                && toolResponse.getResponses().stream()
                        .anyMatch(response -> response.responseData() != null
                                && response.responseData().startsWith("[tool-result-reference "));
    }

    private boolean containsToolResponse(List<Message> messages, String toolName) {
        return messages.stream()
                .filter(ToolResponseMessage.class::isInstance)
                .map(ToolResponseMessage.class::cast)
                .flatMap(message -> message.getResponses().stream())
                .anyMatch(response -> toolName.equals(response.name()));
    }
}
