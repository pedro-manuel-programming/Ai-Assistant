package com.example.harnness.ProfileSettings.SystemPrompt;

import com.example.harnness.ProfileSettings.Chat.ChatService;
import com.example.harnness.ProfileSettings.ProfileSettingsService;
import java.util.Comparator;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SystemPromptService {
    private final ProfileSettingsService labs;
    private final ChatService chats;
    private final SystemPromptRepo prompts;

    public String forModel(Long userId, Long labId, Long chatId, String requestPrompt) {
        var instructions = prompts.findAvailableContent(userId, labId, chatId);
        if (instructions.isEmpty()) return requestPrompt;
        String combined = String.join("\n\n", instructions);
        return requestPrompt == null || requestPrompt.isBlank() ? combined : combined + "\n\n" + requestPrompt;
    }

    @Transactional
    public SystemPrompt create(
            Long userId, Long labId, String name, String description, String content, boolean available) {
        var lab = labs.findById(userId, labId);
        var prompt = prompts.save(new SystemPrompt(lab, name, description, content, available));
        if (available) {
            chats.findAll(userId, labId).forEach(chat -> chat.getSystemPrompts().add(prompt));
        }
        return prompt;
    }

    @Transactional
    public void setAvailable(Long userId, Long labId, Long promptId, boolean available) {
        labs.findById(userId, labId);
        var prompt = findInLab(labId, promptId);
        prompt.setAvailable(available);
        chats.findAll(userId, labId).forEach(chat -> {
            if (available) chat.getSystemPrompts().add(prompt);
            else chat.getSystemPrompts().remove(prompt);
        });
    }

    @Transactional
    public SystemPrompt update(
            Long userId, Long labId, Long promptId, String name, String description, String content) {
        labs.findById(userId, labId);
        var prompt = findInLab(labId, promptId);
        prompt.update(name, description, content);
        return prompt;
    }

    @Transactional
    public void delete(Long userId, Long labId, Long promptId) {
        labs.findById(userId, labId);
        var prompt = findInLab(labId, promptId);
        chats.findAll(userId, labId).forEach(chat -> chat.getSystemPrompts().remove(prompt));
        prompts.delete(prompt);
    }

    public List<SystemPrompt> listForLab(Long userId, Long labId) {
        labs.findById(userId, labId);
        return prompts.findAllByProfileSettings_IdOrderById(labId);
    }

    public List<SystemPrompt> listForChat(Long userId, Long labId, Long chatId) {
        return chats.findById(userId, labId, chatId).getSystemPrompts().stream()
                .sorted(Comparator.comparing(SystemPrompt::getId))
                .toList();
    }

    @Transactional
    public void assignToChat(Long userId, Long labId, Long chatId, Long promptId) {
        var chat = chats.findById(userId, labId, chatId);
        chat.getSystemPrompts().add(findInLab(labId, promptId));
    }

    private SystemPrompt findInLab(Long labId, Long promptId) {
        return prompts.findByIdAndProfileSettings_Id(promptId, labId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "System prompt not found in lab"));
    }
}
