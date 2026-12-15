package com.example.harnness.Controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

import com.example.harnness.ProfileSettings.Chat.Chat;
import com.example.harnness.ProfileSettings.Chat.ChatRoundDto;
import com.example.harnness.ProfileSettings.Chat.ChatService;
import com.example.harnness.ProfileSettings.Chat.FullChatDto;

@RestController
@RequestMapping("/users/{userId}/profile-settings/{profileSettingsId}/chats")
@RequiredArgsConstructor
@Validated
public class ChatController {

    private final ChatService chatService;

    @PostMapping("/full")
    public ResponseEntity<String> fullChat(@Valid @RequestBody FullChatDto dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(chatService.fullChat(dto));
    }

    @PostMapping("/{chatId}/rounds")
    public ResponseEntity<Long> addRound(
            @PathVariable Long userId,
            @PathVariable Long profileSettingsId,
            @PathVariable String chatId,
            @Valid @RequestBody ChatRoundDto dto) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(chatService.addRound(userId, profileSettingsId, chatId, dto));
    }

    @GetMapping(value = "/{chatId}/history", produces = MediaType.APPLICATION_JSON_VALUE)
    public String getHistory(
            @PathVariable Long userId,
            @PathVariable Long profileSettingsId,
            @PathVariable String chatId) {
        return chatService.getHistory(userId, profileSettingsId, chatId);
    }

    @PostMapping
    public ResponseEntity<Chat> create(
            @PathVariable Long userId,
            @PathVariable Long profileSettingsId,
            @Valid @RequestBody Chat chat) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(chatService.create(userId, profileSettingsId, chat));
    }

    @GetMapping
    public List<Chat> findAll(
            @PathVariable Long userId,
            @PathVariable Long profileSettingsId) {
        return chatService.findAll(userId, profileSettingsId);
    }

    @GetMapping("/{id}")
    public Chat findById(
            @PathVariable Long userId,
            @PathVariable Long profileSettingsId,
            @PathVariable Long id) {
        return chatService.findById(userId, profileSettingsId, id);
    }

    @PutMapping("/{id}")
    public Chat update(
            @PathVariable Long userId,
            @PathVariable Long profileSettingsId,
            @PathVariable Long id,
            @Valid @RequestBody Chat chat) {
        return chatService.update(userId, profileSettingsId, id, chat);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @PathVariable Long userId,
            @PathVariable Long profileSettingsId,
            @PathVariable Long id) {
        chatService.delete(userId, profileSettingsId, id);
        return ResponseEntity.noContent().build();
    }
}
