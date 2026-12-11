package com.example.harnness.ProfileSettings.Chat;

import org.springframework.stereotype.Component;

@Component
public class ChatMapper {

    public FullChatDto toDto(Chat chat, String email) {
        return FullChatDto.fromEntity(chat, email);
    }
}
