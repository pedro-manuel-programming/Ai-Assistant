package com.example.harnness.Controller.Profile;

import com.example.harnness.ProfileSettings.SystemPrompt.SystemPrompt;
import com.example.harnness.ProfileSettings.SystemPrompt.SystemPromptService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/users/{userId}/profile-settings/{labId}")
@RequiredArgsConstructor
public class SystemPromptController {
    private final SystemPromptService prompts;

    public record CreatePrompt(
            @NotBlank @Size(max = 255) String name, String description, @NotBlank String content, Boolean available) {}

    public record Availability(@NotNull Boolean available) {}

    public record UpdatePrompt(@NotBlank @Size(max = 255) String name, String description, @NotBlank String content) {}

    @PostMapping("/system-prompts")
    @ResponseStatus(HttpStatus.CREATED)
    public SystemPrompt create(
            @PathVariable Long userId, @PathVariable Long labId, @Valid @RequestBody CreatePrompt request) {
        return prompts.create(
                userId,
                labId,
                request.name(),
                request.description(),
                request.content(),
                !Boolean.FALSE.equals(request.available()));
    }

    @PutMapping("/system-prompts/{promptId}/availability")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void setAvailable(
            @PathVariable Long userId,
            @PathVariable Long labId,
            @PathVariable Long promptId,
            @Valid @RequestBody Availability request) {
        prompts.setAvailable(userId, labId, promptId, request.available());
    }

    @PutMapping("/system-prompts/{promptId}")
    public SystemPrompt update(
            @PathVariable Long userId,
            @PathVariable Long labId,
            @PathVariable Long promptId,
            @Valid @RequestBody UpdatePrompt request) {
        return prompts.update(userId, labId, promptId, request.name(), request.description(), request.content());
    }

    @DeleteMapping("/system-prompts/{promptId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long userId, @PathVariable Long labId, @PathVariable Long promptId) {
        prompts.delete(userId, labId, promptId);
    }

    @GetMapping("/system-prompts")
    public List<SystemPrompt> listForLab(@PathVariable Long userId, @PathVariable Long labId) {
        return prompts.listForLab(userId, labId);
    }

    @GetMapping("/chats/{chatId}/system-prompts")
    public List<SystemPrompt> listForChat(
            @PathVariable Long userId, @PathVariable Long labId, @PathVariable Long chatId) {
        return prompts.listForChat(userId, labId, chatId);
    }

    @PutMapping("/chats/{chatId}/system-prompts/{promptId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void assignToChat(
            @PathVariable Long userId,
            @PathVariable Long labId,
            @PathVariable Long chatId,
            @PathVariable Long promptId) {
        prompts.assignToChat(userId, labId, chatId, promptId);
    }
}
