package com.example.harnness.Controller.System;

import com.example.harnness.Models.Llm.Providers.ChatGptSessions;
import com.example.harnness.Models.Llm.credentials.LlmProviderCredentialService;
import com.example.harnness.User.UserService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.io.IOException;
import java.net.URI;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

// We will change the RequestMapping Path in the future to the /system

@RestController
@RequiredArgsConstructor
public class SystemController {

    private final UserService userService;
    private final LlmProviderCredentialService credentialService;
    private final ChatGptSessions chatGptSessions;

    @GetMapping("/users/{id}/notifications/subscribe")
    public SseEmitter subscribeToNotifications(@PathVariable Long id) {
        return userService.subscribeToNotifications(id);
    }

    @PostMapping("/users/{id}/notifications/{notificationId}/solve")
    public ResponseEntity<Void> solveNotification(
            @PathVariable Long id, @PathVariable Long notificationId, @RequestParam(required = false) String solution) {
        userService.solveNotification(id, notificationId, solution);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/users/{userId}/llm-providers/{providerName}/key")
    public ResponseEntity<Void> saveProviderKey(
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

    @GetMapping("/users/{userId}/llm-providers/{providerName}/status")
    public ProviderKeyStatus providerKeyStatus(@PathVariable Long userId, @PathVariable String providerName) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !String.valueOf(userId).equals(authentication.getName())) {
            throw new ResponseStatusException(org.springframework.http.HttpStatus.FORBIDDEN);
        }
        String provider = credentialService.normalizeProvider(providerName);
        return new ProviderKeyStatus(provider, credentialService.isConfigured(userId, provider));
    }

    public record SaveProviderKeyRequest(@NotBlank String apiKey) {}

    public record ProviderKeyStatus(String provider, boolean configured) {}

    @PostMapping("/llm/chatgpt/login")
    public ResponseEntity<Map<String, URI>> loginChatGpt(Authentication user) throws IOException {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(Map.of("authorizationUrl", chatGptSessions.start(Long.parseLong(user.getName()))));
    }

    @GetMapping(value = "/auth/chatgpt/callback", produces = "text/plain")
    public ResponseEntity<String> chatGptCallback(
            @RequestParam String state,
            @RequestParam(required = false) String code,
            @RequestParam(name = "client_id", required = false) String client,
            @RequestParam(required = false) String error) {
        try {
            chatGptSessions.complete(state, code, client, error);
        } catch (ResponseStatusException exception) {
            return ResponseEntity.status(exception.getStatusCode())
                    .cacheControl(CacheControl.noStore())
                    .header("Referrer-Policy", "no-referrer")
                    .body("ChatGPT sign-in failed or expired. Start a new login from Harnness.");
        }
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .header("Referrer-Policy", "no-referrer")
                .body("ChatGPT connected. You can close this tab and return to Harnness.");
    }

    @GetMapping("/llm/chatgpt/status")
    public ChatGptSessions.Status chatGptStatus(Authentication user) {
        return chatGptSessions.status(Long.parseLong(user.getName()));
    }

    @DeleteMapping("/llm/chatgpt/session")
    public Map<String, Boolean> logoutChatGpt(Authentication user) {
        return Map.of("remoteRevocationConfirmed", chatGptSessions.logout(Long.parseLong(user.getName())));
    }
}
