package com.example.harnness.ProfileSettings.Skill;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SkillRepo extends JpaRepository<Skill, Long> {
    List<Skill> findAllByUser_Id(Long userId);

    List<Skill> findAllByProfileSettings_IdAndProfileSettings_User_Id(Long profileSettingsId, Long userId);

    Optional<Skill> findByIdAndProfileSettings_IdAndProfileSettings_User_Id(
            Long id, Long profileSettingsId, Long userId);
}
