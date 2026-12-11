package com.example.harnness.ProfileSettings.GlobalContext;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.example.harnness.ProfileSettings.ProfileSettings;
import com.example.harnness.ProfileSettings.ProfileSettingsRepo;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class GlobalContextService {

    private final GlobalContextRepo globalContextRepo;
    private final ProfileSettingsRepo profileSettingsRepo;

    @Transactional
    public GlobalContext create(Long userId, Long profileSettingsId, GlobalContext input) {
        ProfileSettings profileSettings = findProfileSettings(userId, profileSettingsId);
        if (globalContextRepo.existsByProfileSettings_IdAndProfileSettings_User_Id(
                profileSettingsId,
                userId)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Global context already exists for profile settings: " + profileSettingsId);
        }

        input.setProfileSettings(profileSettings);
        return globalContextRepo.save(input);
    }

    @Transactional(readOnly = true)
    public GlobalContext find(Long userId, Long profileSettingsId) {
        return globalContextRepo
                .findByProfileSettings_IdAndProfileSettings_User_Id(profileSettingsId, userId)
                .orElseThrow(() -> notFound(profileSettingsId));
    }

    @Transactional
    public GlobalContext update(
            Long userId,
            Long profileSettingsId,
            GlobalContext input) {
        GlobalContext existing = find(userId, profileSettingsId);
        existing.setName(input.getName());
        existing.setDescription(input.getDescription());
        existing.setContent(input.getContent());
        return globalContextRepo.save(existing);
    }

    @Transactional
    public void delete(Long userId, Long profileSettingsId) {
        globalContextRepo.delete(find(userId, profileSettingsId));
    }

    private ProfileSettings findProfileSettings(Long userId, Long profileSettingsId) {
        return profileSettingsRepo
                .findByIdAndUser_Id(profileSettingsId, userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Profile settings not found: " + profileSettingsId));
    }

    private ResponseStatusException notFound(Long profileSettingsId) {
        return new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Global context not found for profile settings: " + profileSettingsId);
    }
}
