package com.example.harnness.ProfileSettings.Chat;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import org.springframework.stereotype.Component;

@Component
public class ChatPool {

    private final Map<String, List<String>> chatsByUser = new ConcurrentHashMap<>();
    private final List<FullChatDto> allChats = new CopyOnWriteArrayList<>();

    public void add(FullChatDto chat) {
        chatsByUser
                .computeIfAbsent(chat.getEmail(), ignored -> new CopyOnWriteArrayList<>())
                .add(chat.getChatId());
        allChats.add(chat);
    }

    public Map<String, List<String>> getChatsByUser() {
        return chatsByUser;
    }

    public List<FullChatDto> getAllChats() {
        return allChats;
    }
}
