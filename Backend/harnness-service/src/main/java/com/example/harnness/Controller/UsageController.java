package com.example.harnness.Controller;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.harnness.ProfileSettings.Chat.UsageData;
import com.example.harnness.ProfileSettings.Chat.UsageService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/users/{userId}/profile-settings/{profileSettingsId}/chats/{chatId}/usage")
@RequiredArgsConstructor
public class UsageController {
    private final UsageService usageService;

    @GetMapping
    public List<UsageData> find(@PathVariable Long userId, @PathVariable Long profileSettingsId, @PathVariable String chatId) {
        return usageService.find(userId, profileSettingsId, chatId);
    }
}
