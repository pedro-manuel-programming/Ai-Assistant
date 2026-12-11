package com.example.harnness.ProfileSettings.Chat.Call;

import java.util.List;

import org.springframework.http.HttpStatus;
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

@RestController
@RequestMapping("/users/{userId}/profile-settings/{profileSettingsId}/chats/{chatId}/calls")
@RequiredArgsConstructor
@Validated
public class CallController {

    private final CallService callService;

    @PostMapping
    public ResponseEntity<Call> create(
            @PathVariable Long userId,
            @PathVariable Long profileSettingsId,
            @PathVariable Long chatId,
            @Valid @RequestBody Call call) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(callService.create(userId, profileSettingsId, chatId, call));
    }

    @GetMapping
    public List<Call> findAll(
            @PathVariable Long userId,
            @PathVariable Long profileSettingsId,
            @PathVariable Long chatId) {
        return callService.findAll(userId, profileSettingsId, chatId);
    }

    @GetMapping("/{id}")
    public Call findById(
            @PathVariable Long userId,
            @PathVariable Long profileSettingsId,
            @PathVariable Long chatId,
            @PathVariable Long id) {
        return callService.findById(userId, profileSettingsId, chatId, id);
    }

    @PutMapping("/{id}")
    public Call update(
            @PathVariable Long userId,
            @PathVariable Long profileSettingsId,
            @PathVariable Long chatId,
            @PathVariable Long id,
            @Valid @RequestBody Call call) {
        return callService.update(userId, profileSettingsId, chatId, id, call);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @PathVariable Long userId,
            @PathVariable Long profileSettingsId,
            @PathVariable Long chatId,
            @PathVariable Long id) {
        callService.delete(userId, profileSettingsId, chatId, id);
        return ResponseEntity.noContent().build();
    }
}
