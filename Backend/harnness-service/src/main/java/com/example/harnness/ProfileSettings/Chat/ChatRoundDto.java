package com.example.harnness.ProfileSettings.Chat;

import com.example.harnness.Models.Llm.Contracts.LlmMediaDto;
import com.example.harnness.Models.Llm.Contracts.McpAppDto;
import jakarta.validation.constraints.NotBlank;
import java.util.List;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class ChatRoundDto {

    @NotBlank
    private String questionContent;

    private String responseContent;

    private String model;

    private int inputTokens;

    private int outputTokens;

    private java.math.BigDecimal reportedCost;

    private List<AttachmentDto> attachments = List.of();

    private List<LlmMediaDto> media = List.of();

    @com.fasterxml.jackson.annotation.JsonProperty("mcp_app")
    private McpAppDto mcpApp;

    @com.fasterxml.jackson.annotation.JsonProperty("mcp_apps")
    private List<McpAppDto> mcpApps = List.of();
}
