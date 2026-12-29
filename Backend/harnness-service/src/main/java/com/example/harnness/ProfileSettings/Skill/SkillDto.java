package com.example.harnness.ProfileSettings.Skill;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class SkillDto {
    private Long id;
    private String name;
    private String description;
    private String content;
    private Long profileSettingsId;
    private String profileName;

    public static SkillDto from(Skill skill) {
        return new SkillDto(
                skill.getId(),
                skill.getName(),
                skill.getDescription(),
                skill.getContent(),
                skill.getProfileSettings().getId(),
                skill.getProfileSettings().getName());
    }
}
