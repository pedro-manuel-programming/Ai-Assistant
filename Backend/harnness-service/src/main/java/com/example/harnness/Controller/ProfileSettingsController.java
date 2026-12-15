package com.example.harnness.Controller;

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

import com.example.harnness.ProfileSettings.ProfileSettings;
import com.example.harnness.ProfileSettings.ProfileSettingsService;

@RestController
@RequestMapping("/users/{userId}/profile-settings")
@RequiredArgsConstructor
@Validated
public class ProfileSettingsController {

    private final ProfileSettingsService profileSettingsService;

    @PostMapping
    public ResponseEntity<ProfileSettings> create(
            @PathVariable Long userId,
            @Valid @RequestBody ProfileSettings profileSettings) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(profileSettingsService.create(userId, profileSettings));
    }

    @GetMapping
    public List<ProfileSettings> findAll(@PathVariable Long userId) {
        return profileSettingsService.findAll(userId);
    }

    @GetMapping("/{id}")
    public ProfileSettings findById(
            @PathVariable Long userId,
            @PathVariable Long id) {
        return profileSettingsService.findById(userId, id);
    }

    @PutMapping("/{id}")
    public ProfileSettings update(
            @PathVariable Long userId,
            @PathVariable Long id,
            @Valid @RequestBody ProfileSettings profileSettings) {
        return profileSettingsService.update(userId, id, profileSettings);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @PathVariable Long userId,
            @PathVariable Long id) {
        profileSettingsService.delete(userId, id);
        return ResponseEntity.noContent().build();
    }
}
