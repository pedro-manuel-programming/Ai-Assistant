package com.example.harnness.Models.Llm;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ToolResultStoreTest {
    @Test
    void storesAndRetrievesResultsByShortHash() {
        ToolResultStore store = new ToolResultStore();

        String id = store.put("native_search_web", "search result");

        assertThat(id).hasSize(16);
        assertThat(store.get(id)).isEqualTo("search result");
        assertThat(store.get("missing")).isNull();
    }
}
