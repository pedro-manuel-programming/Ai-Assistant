package com.example.harnness.Controller.Profile;

import com.example.harnness.ProfileSettings.LabPath.LabPath;
import com.example.harnness.ProfileSettings.LabPath.LabPathService;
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
@RequestMapping("/users/{userId}/profile-settings/{labId}/paths")
@RequiredArgsConstructor
public class LabPathController {
    private final LabPathService pathService;

    @PostMapping
    public ResponseEntity<LabPath> create(
            @PathVariable Long userId, @PathVariable Long labId, @Valid @RequestBody LabPath path) {
        return ResponseEntity.status(HttpStatus.CREATED).body(pathService.create(userId, labId, path));
    }

    @GetMapping
    public List<LabPath> findAll(@PathVariable Long userId, @PathVariable Long labId) {
        return pathService.findAll(userId, labId);
    }

    @PutMapping("/{id}")
    public LabPath update(
            @PathVariable Long userId,
            @PathVariable Long labId,
            @PathVariable Long id,
            @Valid @RequestBody LabPath path) {
        return pathService.update(userId, labId, id, path);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long userId, @PathVariable Long labId, @PathVariable Long id) {
        pathService.delete(userId, labId, id);
        return ResponseEntity.noContent().build();
    }
}
