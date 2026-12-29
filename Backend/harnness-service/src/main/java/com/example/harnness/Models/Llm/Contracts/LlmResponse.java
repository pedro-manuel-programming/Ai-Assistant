package com.example.harnness.Models.Llm.Contracts;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import lombok.Builder;
import lombok.Builder.Default;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Builder
public class LlmResponse {
    boolean metadata; // if is true the response just contain metadata like tokens etec.
    String text;
    Object native_tokens;
    java.math.BigDecimal cost;
    int input_tokens;
    int output_tokens;

    @Default
    List<LlmMediaDto> media = List.of();

    McpAppDto mcp_app;

    @Default
    @JsonProperty("mcp_apps")
    List<McpAppDto> mcp_apps = List.of();
}
