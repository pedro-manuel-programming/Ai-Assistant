package com.example.harnness.ProfileSettings.Chat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.harnness.ProfileSettings.Chat.Call.Call;
import com.example.harnness.ProfileSettings.Chat.Call.CallRepo;
import com.example.harnness.ProfileSettings.ProfileSettings;
import com.example.harnness.ProfileSettings.ProfileSettingsRepo;
import com.example.harnness.User.User;
import com.example.harnness.User.UserRepo;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.ObjectMapper;

@ExtendWith(MockitoExtension.class)
class ChatServiceTest {

    @Mock
    private ChatRepo chatRepo;

    @Mock
    private ProfileSettingsRepo profileSettingsRepo;

    @Mock
    private CallRepo callRepo;

    @Mock
    private UserRepo userRepo;

    @Mock
    private ChatPool chatPool;

    @Mock
    private ChatMapper chatMapper;

    @Mock
    private ObjectMapper objectMapper;

    @InjectMocks
    private ChatService chatService;

    @Test
    void newChatsCopyIndependentPruningDefaultsWithoutChangingOlderChats() {
        ProfileSettings lab = new ProfileSettings();
        when(profileSettingsRepo.findByIdAndUser_Id(2L, 1L)).thenReturn(Optional.of(lab));
        when(chatRepo.save(any(Chat.class))).thenAnswer(invocation -> invocation.getArgument(0));

        lab.setDefaultContextDecisionPruning(true);
        lab.setDefaultToolDecisionPruning(false);
        Chat first = chatService.create(1L, 2L, new Chat());
        lab.setDefaultContextDecisionPruning(false);
        lab.setDefaultToolDecisionPruning(true);
        Chat second = chatService.create(1L, 2L, new Chat());

        assertEquals(Boolean.TRUE, first.getContextDecisionPruning());
        assertEquals(Boolean.FALSE, first.getToolDecisionPruning());
        assertEquals(Boolean.FALSE, second.getContextDecisionPruning());
        assertEquals(Boolean.TRUE, second.getToolDecisionPruning());
    }

    @Test
    void createAssociatesChatWithProfileSettings() {
        ProfileSettings profileSettings = new ProfileSettings();
        Chat chat = new Chat();
        chat.setName("Support chat");
        when(profileSettingsRepo.findByIdAndUser_Id(2L, 1L)).thenReturn(Optional.of(profileSettings));
        when(chatRepo.save(chat)).thenReturn(chat);

        chatService.create(1L, 2L, chat);

        verify(chatRepo).save(chat);
    }

    @Test
    void fullChatCreatesMinimumCallAndReturnsUserChatId() {
        User user = new User();
        user.setEmail("alice@example.com");
        ProfileSettings profileSettings = new ProfileSettings();
        when(userRepo.findById(1L)).thenReturn(Optional.of(user));
        when(profileSettingsRepo.findByIdAndUser_Id(2L, 1L)).thenReturn(Optional.of(profileSettings));
        when(chatRepo.save(any(Chat.class))).thenAnswer(invocation -> {
            Chat chat = invocation.getArgument(0);
            chat.setId(42L);
            return chat;
        });
        when(callRepo.save(any(Call.class))).thenAnswer(invocation -> invocation.getArgument(0));
        FullChatDto savedDto = new FullChatDto();
        savedDto.setChatId("alice@example.com-42");
        savedDto.setEmail("alice@example.com");
        when(chatMapper.toDto(any(Chat.class), eq("alice@example.com"))).thenReturn(savedDto);

        FullChatDto dto = new FullChatDto();
        dto.setUserId(1L);
        dto.setProfileSettingsId(2L);
        dto.setName("Support chat");
        dto.setQuestionContent("Hello");

        String chatId = chatService.fullChat(dto);

        verify(callRepo).save(any(Call.class));
        verify(chatPool).add(any(FullChatDto.class));
        org.junit.jupiter.api.Assertions.assertEquals("alice@example.com-42", chatId);
    }

    @Test
    void addRoundCreatesQuestionAndResponseForChat() throws Exception {
        Chat chat = new Chat();
        when(chatRepo.findByIdAndProfileSettings_IdAndProfileSettings_User_Id(42L, 2L, 1L))
                .thenReturn(Optional.of(chat));

        ChatRoundDto round = new ChatRoundDto();
        round.setQuestionContent("Question");
        round.setResponseContent("Response");
        round.setReportedCost(new java.math.BigDecimal("0.0006"));
        when(objectMapper.writeValueAsString(any())).thenReturn("[]");

        chatService.addRound(1L, 2L, "alice@example.com-42", round);

        var saved = org.mockito.ArgumentCaptor.forClass(Call.class);
        verify(callRepo).save(saved.capture());
        var history = new ObjectMapper().valueToTree(ChatHistoryDto.fromCall(saved.getValue()));
        assertEquals(0.0006, history.path("response").path("reportedCost").asDouble());
    }
}
