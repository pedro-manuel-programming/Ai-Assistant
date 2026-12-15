package com.example.harnness.Controller;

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

import com.example.harnness.ProfileSettings.GlobalContext.GlobalContext;
import com.example.harnness.ProfileSettings.GlobalContext.GlobalContextService;

@RestController
@RequestMapping("/users/{userId}/profile-settings/{profileSettingsId}/global-context")
@RequiredArgsConstructor
@Validated
public class GlobalContextController {

    private final GlobalContextService globalContextService;

    @PostMapping
    public ResponseEntity<GlobalContext> create(
            @PathVariable Long userId,
            @PathVariable Long profileSettingsId,
            @Valid @RequestBody GlobalContext globalContext) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(globalContextService.create(userId, profileSettingsId, globalContext));
    }

    @GetMapping
    public GlobalContext find(
            @PathVariable Long userId,
            @PathVariable Long profileSettingsId) {
        return globalContextService.find(userId, profileSettingsId);
    }

    @PutMapping
    public GlobalContext update(
            @PathVariable Long userId,
            @PathVariable Long profileSettingsId,
            @Valid @RequestBody GlobalContext globalContext) {
        return globalContextService.update(userId, profileSettingsId, globalContext);
    }

    @DeleteMapping
    public ResponseEntity<Void> delete(
            @PathVariable Long userId,
            @PathVariable Long profileSettingsId) {
        globalContextService.delete(userId, profileSettingsId);
        return ResponseEntity.noContent().build();
    }
}
