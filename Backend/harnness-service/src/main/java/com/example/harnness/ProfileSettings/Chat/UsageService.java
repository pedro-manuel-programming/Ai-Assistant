package com.example.harnness.ProfileSettings.Chat;

import java.util.List;
import java.util.ArrayList;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class UsageService {
    private final ChatService chatService;
    private final UsageRepo usageRepo;

    @Transactional(readOnly = true)
    public List<UsageData> find(Long userId, Long profileSettingsId, String chatId) {
        Chat chat = chatService.findByExternalId(userId, profileSettingsId, chatId);
        var usage = usageRepo.findByChat_Id(chat.getId()).orElse(null);
        return usage == null ? List.of() : new ArrayList<>(usage.getData());
    }
}
