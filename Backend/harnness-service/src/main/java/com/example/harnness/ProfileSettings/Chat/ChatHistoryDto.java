package com.example.harnness.ProfileSettings.Chat;

import com.example.harnness.Models.Llm.Contracts.LlmMediaDto;
import com.example.harnness.Models.Llm.Contracts.McpAppDto;
import com.example.harnness.ProfileSettings.Chat.Call.Call;
import com.example.harnness.ProfileSettings.Chat.Response.Consumed.Token.Token;
import java.math.BigDecimal;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Getter;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

@Getter
@AllArgsConstructor
public class ChatHistoryDto {

    private ContentDto question;
    private ContentDto response;

    public static ChatHistoryDto fromCall(Call call) {
        ChatHistoryDto history = new ChatHistoryDto(
                new ContentDto(
                        call.getQuestion().getContent(),
                        parseAttachments(call.getQuestion().getAttachmentMetadata()),
                        inputTokens(call),
                        0),
                call.getResponse() == null
                        ? null
                        : new ContentDto(
                                call.getResponse().getContent(),
                                List.of(),
                                call.getResponse().getId(),
                                parseMedia(call.getResponse().getMediaMetadata()),
                                parseApps(call.getResponse().getMcpAppMetadata()),
                                0,
                                outputTokens(call)));
        if (history.response != null)
            history.response.reportedCost = call.getResponse().getReportedCost();
        return history;
    }

    /** Keeps the model context textual; MCP App HTML is UI state, not conversation history. */
    public static ChatHistoryDto forModelContext(Call call) {
        List<McpAppDto> apps = call.getResponse() == null
                ? List.of()
                : parseApps(call.getResponse().getMcpAppMetadata()).stream()
                        .map(ChatHistoryDto::referenceApp)
                        .toList();
        return new ChatHistoryDto(
                new ContentDto(
                        call.getQuestion().getContent(),
                        parseAttachments(call.getQuestion().getAttachmentMetadata())),
                call.getResponse() == null
                        ? null
                        : new ContentDto(call.getResponse().getContent(), List.of(), null, List.of(), apps, 0, 0));
    }

    private static McpAppDto referenceApp(McpAppDto app) {
        return new McpAppDto(
                app.user(),
                app.labId(),
                app.mcpName(),
                app.toolName(),
                app.resourceUri(),
                app.mimeType(),
                null,
                app.toolInput(),
                app.toolResult(),
                app.metadata());
    }

    @Getter
    public static class ContentDto {
        private String content;
        private List<AttachmentDto> attachments;
        private Long responseId;
        private List<LlmMediaDto> media;
        private int inputTokens;
        private int outputTokens;

        @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
        private BigDecimal reportedCost;

        @com.fasterxml.jackson.annotation.JsonProperty("mcp_app")
        private McpAppDto mcpApp;

        @com.fasterxml.jackson.annotation.JsonProperty("mcp_apps")
        private List<McpAppDto> mcpApps;

        public ContentDto(String content, List<AttachmentDto> attachments) {
            this(content, attachments, List.of());
        }

        public ContentDto(String content, List<AttachmentDto> attachments, int inputTokens, int outputTokens) {
            this(content, attachments, null, List.of(), null, inputTokens, outputTokens);
        }

        public ContentDto(String content, List<AttachmentDto> attachments, List<LlmMediaDto> media) {
            this(content, attachments, null, media, null, 0, 0);
        }

        public ContentDto(
                String content,
                List<AttachmentDto> attachments,
                Long responseId,
                List<LlmMediaDto> media,
                List<McpAppDto> mcpApps,
                int inputTokens,
                int outputTokens) {
            this.content = content;
            this.attachments = attachments;
            this.responseId = responseId;
            this.media = media;
            this.mcpApps = mcpApps == null ? List.of() : mcpApps;
            this.mcpApp = this.mcpApps.isEmpty() ? null : this.mcpApps.get(0);
            this.inputTokens = inputTokens;
            this.outputTokens = outputTokens;
        }
    }

    private static int inputTokens(Call call) {
        return tokenTotal(call, true);
    }

    private static int outputTokens(Call call) {
        return tokenTotal(call, false);
    }

    private static int tokenTotal(Call call, boolean input) {
        if (call.getResponse() == null || call.getResponse().getConsumed() == null) return 0;
        return call.getResponse().getConsumed().getTokens().stream()
                .filter(token -> token.isInput() == input && "tokens".equalsIgnoreCase(token.getMeasureUnit()))
                .map(Token::getAmount)
                .filter(java.util.Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .intValue();
    }

    private static List<AttachmentDto> parseAttachments(String metadata) {
        if (metadata == null || metadata.isBlank()) return List.of();
        try {
            return new ObjectMapper().readValue(metadata, new TypeReference<>() {});
        } catch (Exception exception) {
            return List.of();
        }
    }

    private static List<LlmMediaDto> parseMedia(String metadata) {
        if (metadata == null || metadata.isBlank()) return List.of();
        try {
            return new ObjectMapper().readValue(metadata, new TypeReference<>() {});
        } catch (Exception exception) {
            return List.of();
        }
    }

    private static List<McpAppDto> parseApps(String metadata) {
        if (metadata == null || metadata.isBlank()) return List.of();
        try {
            return new ObjectMapper().readValue(metadata, new TypeReference<List<McpAppDto>>() {});
        } catch (Exception exception) {
            try {
                return List.of(new ObjectMapper().readValue(metadata, McpAppDto.class));
            } catch (Exception ignored) {
                return List.of();
            }
        }
    }
}
