package com.example.harnness.ProfileSettings.Chat;

import jakarta.validation.constraints.NotBlank;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.util.List;

import com.example.harnness.Models.Llm.Contracts.LlmMediaDto;
import com.example.harnness.Models.Llm.Contracts.McpAppDto;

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

    private List<AttachmentDto> attachments = List.of();

    private List<LlmMediaDto> media = List.of();

    @com.fasterxml.jackson.annotation.JsonProperty("mcp_app")
    private McpAppDto mcpApp;

    @com.fasterxml.jackson.annotation.JsonProperty("mcp_apps")
    private List<McpAppDto> mcpApps = List.of();
}
