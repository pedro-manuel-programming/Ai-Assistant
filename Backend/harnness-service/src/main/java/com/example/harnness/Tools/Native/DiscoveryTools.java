package com.example.harnness.Tools.Native;

import com.example.harnness.Models.Llm.DynamicToolSession;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.function.FunctionToolCallback;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

@Component
@RequiredArgsConstructor
class DiscoveryTools {
    private final ObjectMapper objectMapper;

    ToolCallback list(DynamicToolSession session) {
        return FunctionToolCallback.builder("native_list_tools", (Void ignored) -> serialize(session.list()))
                .description(
                        "List tools available in the current lab. Returns each exact tool name, description, and whether it is loaded. For any entry with loaded=false, call native_load_tools with that exact name and wait for the next model step before using it. Never call an unloaded tool.")
                .inputType(Void.class)
                .build();
    }

    ToolCallback load(String name, DynamicToolSession session) {
        return FunctionToolCallback.builder(
                        name,
                        (LoadToolsRequest request) ->
                                serialize(session.load(request == null ? null : request.toolNames())))
                .description(
                        "Load one or more tools by exact name. The loaded tools become available on the next model step; do not call them in the current step. Call native_list_tools first when exact names are unknown.")
                .inputType(LoadToolsRequest.class)
                .build();
    }

    private String serialize(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JacksonException exception) {
            throw new IllegalStateException("Unable to serialize native tool response", exception);
        }
    }

    public record LoadToolsRequest(List<String> toolNames) {}
}
