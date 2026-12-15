package com.example.harnness.ProfileSettings.Chat;

import com.example.harnness.ProfileSettings.Chat.Call.Call;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import java.util.List;
import java.math.BigDecimal;

import com.example.harnness.Models.Llm.Contracts.LlmMediaDto;
import com.example.harnness.Models.Llm.Contracts.McpAppDto;
import com.example.harnness.ProfileSettings.Chat.Response.Consumed.Token.Token;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class ChatHistoryDto {

    private ContentDto question;
    private ContentDto response;

    public static ChatHistoryDto fromCall(Call call) {
        return new ChatHistoryDto(
                new ContentDto(call.getQuestion().getContent(), parseAttachments(call.getQuestion().getAttachmentMetadata()),
                        inputTokens(call), 0),
                call.getResponse() == null
                        ? null
                        : new ContentDto(call.getResponse().getContent(), List.of(),
                                call.getResponse().getId(),
                                parseMedia(call.getResponse().getMediaMetadata()),
                                parseApp(call.getResponse().getMcpAppMetadata()), 0, outputTokens(call)));
    }

    @Getter
    public static class ContentDto {
        private String content;
        private List<AttachmentDto> attachments;
        private Long responseId;
        private List<LlmMediaDto> media;
        private int inputTokens;
        private int outputTokens;
        @com.fasterxml.jackson.annotation.JsonProperty("mcp_app")
        private McpAppDto mcpApp;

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
                McpAppDto mcpApp,
                int inputTokens,
                int outputTokens) {
            this.content = content;
            this.attachments = attachments;
            this.responseId = responseId;
            this.media = media;
            this.mcpApp = mcpApp;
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

    private static McpAppDto parseApp(String metadata) {
        if (metadata == null || metadata.isBlank()) return null;
        try {
            return new ObjectMapper().readValue(metadata, McpAppDto.class);
        } catch (Exception exception) {
            return null;
        }
    }
}
