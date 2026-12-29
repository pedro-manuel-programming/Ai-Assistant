package com.example.harnness.Controller.Profile;

import com.example.harnness.ProfileSettings.Skill.Skill;
import com.example.harnness.ProfileSettings.Skill.SkillDto;
import com.example.harnness.ProfileSettings.Skill.SkillService;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/users/{userId}/profile-settings/{profileSettingsId}/skills")
@RequiredArgsConstructor
public class SkillController {
    private final SkillService skillService;

    @PostMapping
    public ResponseEntity<SkillDto> create(
            @PathVariable Long userId, @PathVariable Long profileSettingsId, @Valid @RequestBody Skill skill) {
        return ResponseEntity.status(HttpStatus.CREATED).body(skillService.create(userId, profileSettingsId, skill));
    }

    @GetMapping
    public List<SkillDto> findAll(@PathVariable Long userId, @PathVariable Long profileSettingsId) {
        return skillService.findAll(userId, profileSettingsId);
    }

    @PutMapping("/{id}")
    public SkillDto update(
            @PathVariable Long userId,
            @PathVariable Long profileSettingsId,
            @PathVariable Long id,
            @Valid @RequestBody Skill skill) {
        return skillService.update(userId, profileSettingsId, id, skill);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @PathVariable Long userId, @PathVariable Long profileSettingsId, @PathVariable Long id) {
        skillService.delete(userId, profileSettingsId, id);
        return ResponseEntity.noContent().build();
    }
}
