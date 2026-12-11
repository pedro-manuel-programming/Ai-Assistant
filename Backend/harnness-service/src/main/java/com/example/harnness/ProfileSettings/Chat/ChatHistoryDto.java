package com.example.harnness.ProfileSettings.Chat;

import com.example.harnness.ProfileSettings.Chat.Call.Call;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class ChatHistoryDto {

    private ContentDto question;
    private ContentDto response;

    public static ChatHistoryDto fromCall(Call call) {
        return new ChatHistoryDto(
                new ContentDto(call.getQuestion().getContent(), parseAttachments(call.getQuestion().getAttachmentMetadata())),
                call.getResponse() == null
                        ? null
                        : new ContentDto(call.getResponse().getContent(), List.of()));
    }

    @Getter
    @AllArgsConstructor
    public static class ContentDto {
        private String content;
        private List<AttachmentDto> attachments;
    }

    private static List<AttachmentDto> parseAttachments(String metadata) {
        if (metadata == null || metadata.isBlank()) return List.of();
        try {
            return new ObjectMapper().readValue(metadata, new TypeReference<>() {});
        } catch (Exception exception) {
            return List.of();
        }
    }
}
