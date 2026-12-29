package com.example.harnness.ProfileSettings.Skill;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.example.harnness.ProfileSettings.ProfileSettings;
import com.example.harnness.ProfileSettings.ProfileSettingsRepo;
import com.example.harnness.User.User;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class SkillServiceTest {
    @Mock
    private SkillRepo skillRepo;

    @Mock
    private ProfileSettingsRepo profileSettingsRepo;

    @InjectMocks
    private SkillService skillService;

    @Test
    void defaultProfileReturnsAllUserSkills() {
        ProfileSettings defaultProfile = profile(10L, "default");
        Skill first = skill(1L, "Writing", defaultProfile);
        ProfileSettings otherProfile = profile(11L, "Research");
        Skill second = skill(2L, "Research", otherProfile);
        when(profileSettingsRepo.findByIdAndUser_Id(10L, 1L)).thenReturn(Optional.of(defaultProfile));
        when(skillRepo.findAllByUser_Id(1L)).thenReturn(List.of(first, second));

        List<SkillDto> result = skillService.findAll(1L, 10L);

        assertThat(result).extracting(SkillDto::getName).containsExactly("Writing", "Research");
    }

    @Test
    void nonDefaultProfileReturnsOnlyItsSkills() {
        ProfileSettings profile = profile(11L, "Research");
        Skill skill = skill(2L, "Research", profile);
        when(profileSettingsRepo.findByIdAndUser_Id(11L, 1L)).thenReturn(Optional.of(profile));
        when(skillRepo.findAllByProfileSettings_IdAndProfileSettings_User_Id(11L, 1L))
                .thenReturn(List.of(skill));

        assertThat(skillService.findAll(1L, 11L)).extracting(SkillDto::getName).containsExactly("Research");
    }

    private ProfileSettings profile(Long id, String name) {
        ProfileSettings profile = new ProfileSettings();
        profile.setId(id);
        profile.setName(name);
        User user = new User();
        user.setId(1L);
        profile.setUser(user);
        return profile;
    }

    private Skill skill(Long id, String name, ProfileSettings profile) {
        Skill skill = new Skill();
        skill.setId(id);
        skill.setName(name);
        skill.setContent(name + " instructions");
        skill.setProfileSettings(profile);
        return skill;
    }
}
