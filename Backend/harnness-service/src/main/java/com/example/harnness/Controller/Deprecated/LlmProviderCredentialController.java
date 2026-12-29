package com.example.harnness.Controller.Deprecated;

import com.example.harnness.Models.Llm.credentials.LlmProviderCredentialService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Profile("deprecated")
@RequestMapping("/users/{userId}/llm-providers")
@RequiredArgsConstructor
public class LlmProviderCredentialController {
    private final LlmProviderCredentialService credentialService;

    // improve this for the future.

    @PostMapping("/{providerName}/key")
    public ResponseEntity<Void> saveKey(
            @PathVariable Long userId,
            @PathVariable String providerName,
            @Valid @RequestBody SaveProviderKeyRequest request) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !String.valueOf(userId).equals(authentication.getName())) {
            return ResponseEntity.status(403).build();
        }
        credentialService.save(userId, providerName, request.apiKey());
        return ResponseEntity.noContent().build();
    }

    public record SaveProviderKeyRequest(@NotBlank String apiKey) {}
}
