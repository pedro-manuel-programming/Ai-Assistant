package com.example.harnness.ProfileSettings.Chat;

import java.util.List;
import java.util.Collections;
import java.util.stream.Collectors;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.example.harnness.ProfileSettings.ProfileSettings;
import com.example.harnness.ProfileSettings.ProfileSettingsRepo;
import com.example.harnness.ProfileSettings.Chat.Call.Call;
import com.example.harnness.ProfileSettings.Chat.Call.CallRepo;
import com.example.harnness.ProfileSettings.Chat.Question.Question;
import com.example.harnness.ProfileSettings.Chat.Response.Response;
import com.example.harnness.User.User;
import com.example.harnness.User.UserRepo;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ChatService {

    private final ChatRepo chatRepo;
    private final ProfileSettingsRepo profileSettingsRepo;
    private final CallRepo callRepo;
    private final UserRepo userRepo;
    private final ChatPool chatPool;
    private final ObjectMapper objectMapper;
    private final ChatMapper chatMapper;

    @Transactional
    public void addRound(
            Long userId,
            Long profileSettingsId,
            String chatId,
            ChatRoundDto dto) {
        Chat chat = findByExternalId(userId, profileSettingsId, chatId);

        Question question = new Question();
        question.setContent(dto.getQuestionContent());
        try {
            question.setAttachmentMetadata(objectMapper.writeValueAsString(
                    dto.getAttachments() == null ? Collections.emptyList() : dto.getAttachments()));
        } catch (JsonProcessingException exception) {
            throw new IllegalArgumentException("Could not serialize attachment metadata", exception);
        }

        Response response = null;
        if (dto.getResponseContent() != null && !dto.getResponseContent().isBlank()) {
            response = new Response();
            response.setContent(dto.getResponseContent());
        }

        Call call = new Call();
        call.setChat(chat);
        call.setQuestion(question);
        call.setResponse(response);
        call.setHasResponse(response != null);
        callRepo.save(call);
        chat.getCalls().add(call);
    }

    @Transactional(readOnly = true)
    public String getHistory(Long userId, Long profileSettingsId, String chatId) {
        Chat chat = findByExternalId(userId, profileSettingsId, chatId);
        List<ChatHistoryDto> history = callRepo.findAllByChat_IdOrderByCreatedDateAsc(chat.getId())
                .stream()
                .map(ChatHistoryDto::fromCall)
                .collect(Collectors.toList());

        try {
            return objectMapper.writeValueAsString(history);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Could not serialize chat history", exception);
        }
    }

    @Transactional
    public String fullChat(FullChatDto dto) {
        User user = userRepo.findById(dto.getUserId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "User not found: " + dto.getUserId()));
        ProfileSettings profileSettings = findProfileSettings(dto.getUserId(), dto.getProfileSettingsId());

        Chat chat = new Chat();
        chat.setName(dto.getName());
        chat.setDescription(dto.getDescription());
        chat.setProfileSettings(profileSettings);
        Chat savedChat = chatRepo.save(chat);

        Question question = new Question();
        question.setContent(dto.getQuestionContent());

        Call call = new Call();
        call.setChat(savedChat);
        call.setQuestion(question);
        call.setHasResponse(false);
        callRepo.save(call);
        savedChat.getCalls().add(call);

        FullChatDto savedDto = chatMapper.toDto(savedChat, user.getEmail());
        chatPool.add(savedDto);
        return savedDto.getChatId();
    }

    @Transactional
    public Chat create(Long userId, Long profileSettingsId, Chat chat) {
        chat.setProfileSettings(findProfileSettings(userId, profileSettingsId));
        return chatRepo.save(chat);
    }

    @Transactional(readOnly = true)
    public List<Chat> findAll(Long userId, Long profileSettingsId) {
        findProfileSettings(userId, profileSettingsId);
        return chatRepo.findAllByProfileSettings_IdAndProfileSettings_User_Id(
                profileSettingsId,
                userId);
    }

    @Transactional(readOnly = true)
    public Chat findById(Long userId, Long profileSettingsId, Long id) {
        return chatRepo.findByIdAndProfileSettings_IdAndProfileSettings_User_Id(
                        id,
                        profileSettingsId,
                        userId)
                .orElseThrow(() -> notFound(id));
    }

    @Transactional
    public Chat update(Long userId, Long profileSettingsId, Long id, Chat input) {
        Chat existing = findById(userId, profileSettingsId, id);
        existing.setName(input.getName());
        existing.setDescription(input.getDescription());
        existing.setPinned(input.isPinned());
        return chatRepo.save(existing);
    }

    @Transactional
    public void delete(Long userId, Long profileSettingsId, Long id) {
        chatRepo.delete(findById(userId, profileSettingsId, id));
    }

    private ProfileSettings findProfileSettings(Long userId, Long profileSettingsId) {
        return profileSettingsRepo
                .findByIdAndUser_Id(profileSettingsId, userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Profile settings not found: " + profileSettingsId));
    }

    private Chat findByExternalId(Long userId, Long profileSettingsId, String chatId) {
        int separator = chatId == null ? -1 : chatId.lastIndexOf('-');
        String databaseId = separator < 0 ? chatId : chatId.substring(separator + 1);
        try {
            return findById(userId, profileSettingsId, Long.valueOf(databaseId));
        } catch (NumberFormatException exception) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Chat not found: " + chatId);
        }
    }

    private ResponseStatusException notFound(Long id) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Chat not found: " + id);
    }

}
