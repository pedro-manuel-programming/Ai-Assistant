package com.example.harnness.ProfileSettings.Mcp;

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

@RestController("profileMcpController")
@RequestMapping("/users/{userId}/profile-settings/{profileSettingsId}/mcps")
@RequiredArgsConstructor
@Validated
public class McpController {

    private final McpService mcpService;

    @PostMapping
    public ResponseEntity<Mcp> create(
            @PathVariable Long userId,
            @PathVariable Long profileSettingsId,
            @Valid @RequestBody Mcp mcp) {
        return ResponseEntity.status(HttpStatus.CREATED).body(mcpService.create(userId, profileSettingsId, mcp));
    }

    @GetMapping
    public List<Mcp> findAll(@PathVariable Long userId, @PathVariable Long profileSettingsId) {
        return mcpService.findAll(userId, profileSettingsId);
    }

    @GetMapping("/{id}")
    public Mcp findById(
            @PathVariable Long userId,
            @PathVariable Long profileSettingsId,
            @PathVariable Long id) {
        return mcpService.findById(userId, profileSettingsId, id);
    }

    @PutMapping("/{id}")
    public Mcp update(
            @PathVariable Long userId,
            @PathVariable Long profileSettingsId,
            @PathVariable Long id,
            @Valid @RequestBody Mcp mcp) {
        return mcpService.update(userId, profileSettingsId, id, mcp);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @PathVariable Long userId,
            @PathVariable Long profileSettingsId,
            @PathVariable Long id) {
        mcpService.delete(userId, profileSettingsId, id);
        return ResponseEntity.noContent().build();
    }
}
