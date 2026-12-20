package com.example.harnness.ProfileSettings.Skill;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.example.harnness.ProfileSettings.ProfileSettings;
import com.example.harnness.ProfileSettings.ProfileSettingsRepo;
import com.example.harnness.User.User;
import com.example.harnness.User.UserService;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class SkillService {
    private final SkillRepo skillRepo;
    private final ProfileSettingsRepo profileSettingsRepo;

    @Transactional
    public SkillDto create(Long userId, Long profileSettingsId, Skill input) {
        ProfileSettings profile = findProfile(userId, profileSettingsId);
        input.setId(null);
        input.setUser(profile.getUser());
        input.setProfileSettings(profile);
        return SkillDto.from(skillRepo.save(input));
    }

    @Transactional(readOnly = true)
    public List<SkillDto> findAll(Long userId, Long profileSettingsId) {
        ProfileSettings profile = findProfile(userId, profileSettingsId);
        List<Skill> skills = UserService.DEFAULT_PROFILE_NAME.equalsIgnoreCase(profile.getName())
                ? skillRepo.findAllByUser_Id(userId)
                : skillRepo.findAllByProfileSettings_IdAndProfileSettings_User_Id(profileSettingsId, userId);
        return skills.stream().map(SkillDto::from).toList();
    }

    @Transactional(readOnly = true)
    public List<Skill> findForModel(Long userId, Long profileSettingsId, String profileName) {
        if (UserService.DEFAULT_PROFILE_NAME.equalsIgnoreCase(profileName)) {
            return skillRepo.findAllByUser_Id(userId);
        }
        return skillRepo.findAllByProfileSettings_IdAndProfileSettings_User_Id(profileSettingsId, userId);
    }

    @Transactional
    public SkillDto update(Long userId, Long profileSettingsId, Long id, Skill input) {
        Skill existing = findOwned(userId, profileSettingsId, id);
        existing.setName(input.getName());
        existing.setDescription(input.getDescription());
        existing.setContent(input.getContent());
        return SkillDto.from(skillRepo.save(existing));
    }

    @Transactional
    public void delete(Long userId, Long profileSettingsId, Long id) {
        skillRepo.delete(findOwned(userId, profileSettingsId, id));
    }

    private Skill findOwned(Long userId, Long profileSettingsId, Long id) {
        return skillRepo.findByIdAndProfileSettings_IdAndProfileSettings_User_Id(id, profileSettingsId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Skill not found: " + id));
    }

    private ProfileSettings findProfile(Long userId, Long id) {
        return profileSettingsRepo.findByIdAndUser_Id(id, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Profile settings not found: " + id));
    }
}
