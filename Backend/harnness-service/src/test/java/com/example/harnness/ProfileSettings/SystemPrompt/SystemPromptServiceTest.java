package com.example.harnness.ProfileSettings.SystemPrompt;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.example.harnness.ProfileSettings.Chat.Chat;
import com.example.harnness.ProfileSettings.Chat.ChatService;
import com.example.harnness.ProfileSettings.ProfileSettings;
import com.example.harnness.ProfileSettings.ProfileSettingsService;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class SystemPromptServiceTest {
    private final ProfileSettingsService labs = mock(ProfileSettingsService.class);
    private final ChatService chats = mock(ChatService.class);
    private final SystemPromptRepo prompts = mock(SystemPromptRepo.class);
    private final SystemPromptService service = new SystemPromptService(labs, chats, prompts);

    @Test
    void createsPromptInOwnedLab() {
        var lab = new ProfileSettings();
        when(labs.findById(1L, 2L)).thenReturn(lab);
        when(chats.findAll(1L, 2L)).thenReturn(List.of());
        when(prompts.save(any(SystemPrompt.class))).thenAnswer(call -> call.getArgument(0));

        var prompt = service.create(1L, 2L, "Editor", "Copy editing", "Fix grammar.", true);

        assertSame(lab, prompt.getProfileSettings());
        assertEquals("Editor", prompt.getName());
        assertEquals("Copy editing", prompt.getDescription());
        assertEquals("Fix grammar.", prompt.getContent());
        assertTrue(prompt.isAvailable());
    }

    @Test
    void disablingPromptRemovesAssignmentFromEveryChat() {
        var chat = new Chat();
        var lab = new ProfileSettings();
        var prompt = new SystemPrompt(lab, "Editor", null, "Fix grammar.", true);
        when(labs.findById(1L, 2L)).thenReturn(lab);
        when(chats.findAll(1L, 2L)).thenReturn(List.of(chat));
        when(chats.findById(1L, 2L, 3L)).thenReturn(chat);
        when(prompts.findByIdAndProfileSettings_Id(5L, 2L)).thenReturn(Optional.of(prompt));
        service.assignToChat(1L, 2L, 3L, 5L);
        service.setAvailable(1L, 2L, 5L, false);
        assertFalse(prompt.isAvailable());
        assertTrue(service.listForChat(1L, 2L, 3L).isEmpty());
    }

    @Test
    void combinesAvailableInstructionsBeforeRequestPrompt() {
        when(prompts.findAvailableContent(1L, 2L, 3L)).thenReturn(List.of("First", "Second"));
        assertEquals("First\n\nSecond\n\nCustom", service.forModel(1L, 2L, 3L, "Custom"));
        assertEquals("First\n\nSecond", service.forModel(1L, 2L, 3L, null));
        assertEquals("Custom", service.forModel(1L, 2L, 4L, "Custom"));
    }

    @Test
    void sharesPromptsWithoutDuplicatingAssignments() {
        when(chats.findById(1L, 2L, 3L)).thenReturn(new Chat());
        when(chats.findById(1L, 2L, 4L)).thenReturn(new Chat());
        var first = mock(SystemPrompt.class);
        var second = mock(SystemPrompt.class);
        when(first.getId()).thenReturn(5L);
        when(second.getId()).thenReturn(6L);
        when(prompts.findByIdAndProfileSettings_Id(5L, 2L)).thenReturn(Optional.of(first));
        when(prompts.findByIdAndProfileSettings_Id(6L, 2L)).thenReturn(Optional.of(second));

        service.assignToChat(1L, 2L, 3L, 6L);
        service.assignToChat(1L, 2L, 3L, 5L);
        service.assignToChat(1L, 2L, 3L, 5L);
        service.assignToChat(1L, 2L, 4L, 5L);

        assertEquals(List.of(first, second), service.listForChat(1L, 2L, 3L));
        assertEquals(List.of(first), service.listForChat(1L, 2L, 4L));
    }

    @Test
    void rejectsPromptOutsideChatLab() {
        var chat = new Chat();
        when(chats.findById(1L, 2L, 3L)).thenReturn(chat);
        when(prompts.findByIdAndProfileSettings_Id(5L, 2L)).thenReturn(Optional.empty());

        var error = assertThrows(ResponseStatusException.class, () -> service.assignToChat(1L, 2L, 3L, 5L));

        assertEquals(HttpStatus.NOT_FOUND, error.getStatusCode());
        assertTrue(chat.getSystemPrompts().isEmpty());
    }
}
