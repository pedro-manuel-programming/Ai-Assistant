package com.example.harnness.Controller.Deprecated;

import com.example.harnness.Models.Llm.Providers.ChatGptSessions;
import java.io.IOException;
import java.net.URI;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@Profile("deprecated")
@RequiredArgsConstructor
public class ChatGptController {
    private final ChatGptSessions sessions;

    @PostMapping("/llm/chatgpt/login")
    public ResponseEntity<Map<String, URI>> login(Authentication user) throws IOException {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(Map.of("authorizationUrl", sessions.start(Long.parseLong(user.getName()))));
    }

    @GetMapping(value = "/auth/chatgpt/callback", produces = "text/plain")
    public ResponseEntity<String> callback(
            @RequestParam String state,
            @RequestParam(required = false) String code,
            @RequestParam(name = "client_id", required = false) String client,
            @RequestParam(required = false) String error) {
        try {
            sessions.complete(state, code, client, error);
        } catch (ResponseStatusException e) {
            return ResponseEntity.status(e.getStatusCode())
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
    public ChatGptSessions.Status status(Authentication user) {
        return sessions.status(Long.parseLong(user.getName()));
    }

    @DeleteMapping("/llm/chatgpt/session")
    public Map<String, Boolean> logout(Authentication user) {
        return Map.of("remoteRevocationConfirmed", sessions.logout(Long.parseLong(user.getName())));
    }
}
