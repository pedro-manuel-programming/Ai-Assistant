package com.example.harnness.ProfileSettings.Chat.Call;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.example.harnness.ProfileSettings.Chat.Chat;
import com.example.harnness.ProfileSettings.Chat.ChatRepo;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class CallService {

    private final CallRepo callRepo;
    private final ChatRepo chatRepo;

    @Transactional
    public Call create(Long userId, Long profileSettingsId, Long chatId, Call call) {
        call.setChat(findChat(userId, profileSettingsId, chatId));
        synchronizeResponseFlag(call);
        return callRepo.save(call);
    }

    @Transactional(readOnly = true)
    public List<Call> findAll(Long userId, Long profileSettingsId, Long chatId) {
        findChat(userId, profileSettingsId, chatId);
        return callRepo.findAllByChat_IdAndChat_ProfileSettings_IdAndChat_ProfileSettings_User_Id(
                chatId,
                profileSettingsId,
                userId);
    }

    @Transactional(readOnly = true)
    public Call findById(
            Long userId,
            Long profileSettingsId,
            Long chatId,
            Long id) {
        return callRepo
                .findByIdAndChat_IdAndChat_ProfileSettings_IdAndChat_ProfileSettings_User_Id(
                        id,
                        chatId,
                        profileSettingsId,
                        userId)
                .orElseThrow(() -> notFound(id));
    }

    @Transactional
    public Call update(
            Long userId,
            Long profileSettingsId,
            Long chatId,
            Long id,
            Call input) {
        Call existing = findById(userId, profileSettingsId, chatId, id);
        existing.setQuestion(input.getQuestion());
        existing.setResponse(input.getResponse());
        synchronizeResponseFlag(existing);
        return callRepo.save(existing);
    }

    @Transactional
    public void delete(Long userId, Long profileSettingsId, Long chatId, Long id) {
        callRepo.delete(findById(userId, profileSettingsId, chatId, id));
    }

    private Chat findChat(Long userId, Long profileSettingsId, Long chatId) {
        return chatRepo
                .findByIdAndProfileSettings_IdAndProfileSettings_User_Id(
                        chatId,
                        profileSettingsId,
                        userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Chat not found: " + chatId));
    }

    private void synchronizeResponseFlag(Call call) {
        call.setHasResponse(call.getResponse() != null);
    }

    private ResponseStatusException notFound(Long id) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Call not found: " + id);
    }
}
