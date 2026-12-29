package com.example.harnness.Models.Llm;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.function.FunctionToolCallback;

class DynamicToolSessionTest {

    @Test
    void listsAndLoadsCatalogToolsWithoutExposingThemInitially() {
        ToolCallback search = tool("demo__search", "Search demo data");
        ToolCallback control = tool("native_list_tools", "List tools");
        DynamicToolSession session = new DynamicToolSession(List.of(search));
        session.setAlwaysPresent(List.of(control));

        assertThat(session.snapshot())
                .extracting(tool -> tool.getToolDefinition().name())
                .containsExactly("native_list_tools");
        assertThat(session.list())
                .containsExactly(new DynamicToolSession.ToolCatalogEntry("demo__search", "Search demo data", false));

        session.load(List.of("demo__search", "demo__search"));

        assertThat(session.snapshot())
                .extracting(tool -> tool.getToolDefinition().name())
                .containsExactly("native_list_tools", "demo__search");
        assertThat(session.list().get(0).loaded()).isTrue();
    }

    @Test
    void rejectsUnknownToolsWithoutPartiallyLoadingTheRequest() {
        DynamicToolSession session = new DynamicToolSession(List.of(tool("demo__search", "Search")));

        assertThatThrownBy(() -> session.load(List.of("demo__search", "missing__tool")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("missing__tool");
        assertThat(session.snapshot()).isEmpty();
    }

    private ToolCallback tool(String name, String description) {
        return FunctionToolCallback.builder(name, (Void ignored) -> "ok")
                .description(description)
                .inputType(Void.class)
                .build();
    }
}
