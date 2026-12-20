package com.example.harnness.ProfileSettings;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.example.harnness.User.User;
import com.example.harnness.User.UserRepo;
import com.example.harnness.Tools.Native.NativeToolService;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ProfileSettingsService {

    private final ProfileSettingsRepo profileSettingsRepo;
    private final UserRepo userRepo;
    private final NativeToolService nativeToolService;

    @Transactional
    public ProfileSettings create(Long userId, ProfileSettings profileSettings) {
        profileSettings.setUser(findUser(userId));
        ProfileSettings saved = profileSettingsRepo.save(profileSettings);
        if (nativeToolService != null) nativeToolService.ensureDefaults(saved);
        return applyLocalFileRoutes(userId, saved);
    }

    @Transactional
    public List<ProfileSettings> findAll(Long userId) {
        findUser(userId);
        return profileSettingsRepo.findAllByUser_Id(userId).stream()
                .map(profile -> {
                    if (nativeToolService != null) nativeToolService.ensureDefaults(profile);
                    return withLocalFileRoutes(userId, profile);
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public ProfileSettings findByName(String name) {
        return profileSettingsRepo.findByNameIgnoreCase(name)
                .orElseThrow(() -> notFoundByName(name));
    }

    @Transactional(readOnly = true)
    public ProfileSettings findByUserAndName(Long userId, String name) {
        findUser(userId);
        return profileSettingsRepo.findByUser_IdAndNameIgnoreCase(userId, name)
                .orElseThrow(() -> notFoundByName(name));
    }

    @Transactional(readOnly = true)
    public ProfileSettings findById(Long userId, Long id) {
        return profileSettingsRepo.findByIdAndUser_Id(id, userId)
                .orElseThrow(() -> notFound(id));
    }

    @Transactional
    public ProfileSettings update(Long userId, Long id, ProfileSettings input) {
        ProfileSettings existing = findById(userId, id);
        existing.setName(input.getName());
        existing.setDescription(input.getDescription());
        existing.setDocumentsUrlUploader(input.getDocumentsUrlUploader());
        existing.setDocumentsUrlDownloader(input.getDocumentsUrlDownloader());
        existing.setChatNameNominator(input.getChatNameNominator());
        if (input.getDefaultContextDecisionPruning() != null) {
            existing.setDefaultContextDecisionPruning(input.getDefaultContextDecisionPruning());
        }
        if (input.getDefaultToolDecisionPruning() != null) {
            existing.setDefaultToolDecisionPruning(input.getDefaultToolDecisionPruning());
        }
        if (input.getDefaultSkillDecisionPruning() != null) {
            existing.setDefaultSkillDecisionPruning(input.getDefaultSkillDecisionPruning());
        }
        if (input.getDefaultContextDecisionModel() != null) {
            existing.setDefaultContextDecisionModel(input.getDefaultContextDecisionModel());
        }
        if (input.getDefaultToolDecisionModel() != null) {
            existing.setDefaultToolDecisionModel(input.getDefaultToolDecisionModel());
        }
        if (input.getDefaultDecisionThreshold() != null) {
            existing.setDefaultDecisionThreshold(input.getDefaultDecisionThreshold());
        }
        if (input.getDefaultSkillDecisionModel() != null) {
            existing.setDefaultSkillDecisionModel(input.getDefaultSkillDecisionModel());
        }
        return withLocalFileRoutes(userId, profileSettingsRepo.save(existing));
    }

    @Transactional
    public void delete(Long userId, Long id) {
        ProfileSettings existing = findById(userId, id);
        profileSettingsRepo.delete(existing);
    }

    private User findUser(Long userId) {
        return userRepo.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "User not found: " + userId));
    }

    private ProfileSettings withLocalFileRoutes(Long userId, ProfileSettings profile) {
        ProfileSettings updated = applyLocalFileRoutes(userId, profile);
        return profileSettingsRepo.save(updated);
    }

    private ProfileSettings applyLocalFileRoutes(Long userId, ProfileSettings profile) {
        String base = "/users/" + userId + "/profile-settings/" + profile.getId() + "/files";
        if (profile.getDocumentsUrlUploader() == null || profile.getDocumentsUrlUploader().isBlank()) {
            profile.setDocumentsUrlUploader(base);
        }
        if (profile.getDocumentsUrlDownloader() == null || profile.getDocumentsUrlDownloader().isBlank()) {
            profile.setDocumentsUrlDownloader(base + "/{fileName}");
        }
        return profile;
    }

    private ResponseStatusException notFound(Long id) {
        return new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Profile settings not found: " + id);
    }

    private ResponseStatusException notFoundByName(String name) {
        return new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Profile settings not found with name: " + name);
    }
}
