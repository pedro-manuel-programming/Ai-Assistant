package com.example.harnness.ProfileSettings;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.example.harnness.User.User;
import com.example.harnness.User.UserRepo;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ProfileSettingsService {

    private final ProfileSettingsRepo profileSettingsRepo;
    private final UserRepo userRepo;

    @Transactional
    public ProfileSettings create(Long userId, ProfileSettings profileSettings) {
        profileSettings.setUser(findUser(userId));
        return profileSettingsRepo.save(profileSettings);
    }

    @Transactional(readOnly = true)
    public List<ProfileSettings> findAll(Long userId) {
        findUser(userId);
        return profileSettingsRepo.findAllByUser_Id(userId);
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
        return profileSettingsRepo.save(existing);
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
