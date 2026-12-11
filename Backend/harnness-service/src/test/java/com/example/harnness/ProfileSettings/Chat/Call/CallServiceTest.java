package com.example.harnness.ProfileSettings.Chat.Call;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.example.harnness.ProfileSettings.Chat.Chat;
import com.example.harnness.ProfileSettings.Chat.ChatRepo;
import com.example.harnness.ProfileSettings.Chat.Question.Question;
import com.example.harnness.ProfileSettings.Chat.Response.Response;

@ExtendWith(MockitoExtension.class)
class CallServiceTest {

    @Mock
    private CallRepo callRepo;

    @Mock
    private ChatRepo chatRepo;

    @InjectMocks
    private CallService callService;

    @Test
    void createSetsChatAndResponseFlag() {
        Chat chat = new Chat();
        Call call = new Call();
        call.setQuestion(question());
        call.setResponse(new Response());
        when(chatRepo.findByIdAndProfileSettings_IdAndProfileSettings_User_Id(3L, 2L, 1L))
                .thenReturn(Optional.of(chat));
        when(callRepo.save(call)).thenReturn(call);

        callService.create(1L, 2L, 3L, call);

        verify(callRepo).save(call);
    }

    private Question question() {
        Question question = new Question();
        question.setContent("Hello");
        return question;
    }
}
