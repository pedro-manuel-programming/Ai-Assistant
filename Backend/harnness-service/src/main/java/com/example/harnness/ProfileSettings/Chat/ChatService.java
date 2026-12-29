package com.example.harnness.ProfileSettings.Chat;

import com.example.harnness.Models.Llm.Contracts.LlmMediaDto;
import com.example.harnness.ProfileSettings.Chat.Call.Call;
import com.example.harnness.ProfileSettings.Chat.Call.CallRepo;
import com.example.harnness.ProfileSettings.Chat.Question.Question;
import com.example.harnness.ProfileSettings.Chat.Response.Consumed.Consumed;
import com.example.harnness.ProfileSettings.Chat.Response.Consumed.Token.Token;
import com.example.harnness.ProfileSettings.Chat.Response.Response;
import com.example.harnness.ProfileSettings.ProfileSettings;
import com.example.harnness.ProfileSettings.ProfileSettingsRepo;
import com.example.harnness.ProfileSettings.SystemPrompt.SystemPrompt;
import com.example.harnness.User.User;
import com.example.harnness.User.UserRepo;
import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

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
    private final UsageRepo usageRepo;

    @Transactional
    public Long addRound(Long userId, Long profileSettingsId, String chatId, ChatRoundDto dto) {
        Chat chat = findByExternalId(userId, profileSettingsId, chatId);

        Question question = new Question();
        question.setContent(dto.getQuestionContent());
        try {
            question.setAttachmentMetadata(objectMapper.writeValueAsString(
                    dto.getAttachments() == null ? Collections.emptyList() : dto.getAttachments()));
        } catch (JacksonException exception) {
            throw new IllegalArgumentException("Could not serialize attachment metadata", exception);
        }

        Response response = null;
        if ((dto.getResponseContent() != null && !dto.getResponseContent().isBlank())
                || (dto.getMedia() != null && !dto.getMedia().isEmpty())
                || dto.getMcpApp() != null
                || (dto.getMcpApps() != null && !dto.getMcpApps().isEmpty())) {
            response = new Response();
            response.setReportedCost(dto.getReportedCost());
            response.setContent(dto.getResponseContent() == null ? "" : dto.getResponseContent());
            Consumed consumed = new Consumed();
            consumed.setTotalCost(BigDecimal.ZERO);
            if (dto.getInputTokens() > 0) consumed.getTokens().add(token("input", dto.getInputTokens(), true));
            if (dto.getOutputTokens() > 0) consumed.getTokens().add(token("output", dto.getOutputTokens(), false));
            response.setConsumed(consumed);
            try {
                response.setMediaMetadata(objectMapper.writeValueAsString(
                        dto.getMedia() == null ? Collections.emptyList() : dto.getMedia()));
                response.setMcpAppMetadata(objectMapper.writeValueAsString(
                        dto.getMcpApps() == null || dto.getMcpApps().isEmpty()
                                ? (dto.getMcpApp() == null ? Collections.emptyList() : List.of(dto.getMcpApp()))
                                : dto.getMcpApps()));
            } catch (JacksonException exception) {
                throw new IllegalArgumentException("Could not serialize response media", exception);
            }
        }

        Call call = new Call();
        call.setChat(chat);
        call.setQuestion(question);
        call.setResponse(response);
        call.setHasResponse(response != null);
        callRepo.save(call);
        chat.getCalls().add(call);
        if (response != null && (dto.getInputTokens() > 0 || dto.getOutputTokens() > 0)) {
            Usage usage = usageRepo.findByChat_Id(chat.getId()).orElseGet(() -> {
                Usage created = new Usage();
                created.setChat(chat);
                return created;
            });
            addUsage(usage, dto.getModel(), "input", dto.getInputTokens());
            addUsage(usage, dto.getModel(), "output", dto.getOutputTokens());
            usageRepo.save(usage);
        }
        return response == null ? null : response.getId();
    }

    private void addUsage(Usage usage, String model, String tokenType, int tokens) {
        if (tokens <= 0) return;
        UsageData data = new UsageData();
        data.setUsage(usage);
        data.setModel(model == null ? "unknown" : model);
        data.setTokenType(tokenType);
        data.setTokens(tokens);
        usage.getData().add(data);
    }

    private Token token(String model, int amount, boolean input) {
        Token token = new Token();
        token.setModel(model);
        token.setInput(input);
        token.setMeasureUnit("tokens");
        token.setAmount(BigDecimal.valueOf(amount));
        return token;
    }

    @Transactional(readOnly = true)
    public String getHistory(Long userId, Long profileSettingsId, String chatId) {
        return serializeHistory(userId, profileSettingsId, chatId, false);
    }

    /** Load history for a chat already resolved within the caller's user and profile scope. */
    @Transactional(readOnly = true)
    public List<ChatHistoryDto> getModelHistory(Chat chat) {
        return callRepo.findAllByChat_IdOrderByCreatedDateAsc(chat.getId()).stream()
                .map(ChatHistoryDto::forModelContext)
                .toList();
    }

    private String serializeHistory(Long userId, Long profileSettingsId, String chatId, boolean modelContext) {
        Chat chat = findByExternalId(userId, profileSettingsId, chatId);
        List<ChatHistoryDto> history = callRepo.findAllByChat_IdOrderByCreatedDateAsc(chat.getId()).stream()
                .map(modelContext ? ChatHistoryDto::forModelContext : ChatHistoryDto::fromCall)
                .collect(Collectors.toList());

        try {
            return objectMapper.writeValueAsString(history);
        } catch (JacksonException exception) {
            throw new IllegalStateException("Could not serialize chat history", exception);
        }
    }

    @Transactional(readOnly = true)
    public List<LlmMediaDto> getMediaContext(Long userId, Long profileSettingsId, String chatId) {
        Chat chat = findByExternalId(userId, profileSettingsId, chatId);
        return callRepo.findAllByChat_IdOrderByCreatedDateAsc(chat.getId()).stream()
                .flatMap(call -> {
                    List<LlmMediaDto> media = parseMedia(
                            call.getResponse() == null
                                    ? null
                                    : call.getResponse().getMediaMetadata());
                    parseAttachments(call.getQuestion().getAttachmentMetadata()).stream()
                            .filter(attachment -> attachment.getPath() != null
                                    && !attachment.getPath().isBlank())
                            .map(attachment -> new LlmMediaDto(
                                    contentType(attachment.getReference()),
                                    null,
                                    attachment.getPath(),
                                    attachment.getReference()))
                            .forEach(media::add);
                    return media.stream();
                })
                .toList();
    }

    @Transactional
    public String fullChat(FullChatDto dto) {
        User user = userRepo.findById(dto.getUserId())
                .orElseThrow(
                        () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found: " + dto.getUserId()));
        ProfileSettings profileSettings = findProfileSettings(dto.getUserId(), dto.getProfileSettingsId());

        Chat chat = new Chat();
        chat.setName(dto.getName());
        chat.setDescription(dto.getDescription());
        chat.setProfileSettings(profileSettings);
        assignAvailableSystemPrompts(profileSettings, chat);
        if (chat.getContextDecisionPruning() == null) {
            chat.setContextDecisionPruning(Boolean.TRUE.equals(profileSettings.getDefaultContextDecisionPruning()));
        }
        if (chat.getToolDecisionPruning() == null) {
            chat.setToolDecisionPruning(Boolean.TRUE.equals(profileSettings.getDefaultToolDecisionPruning()));
        }
        if (chat.getSkillDecisionPruning() == null) {
            chat.setSkillDecisionPruning(Boolean.TRUE.equals(profileSettings.getDefaultSkillDecisionPruning()));
        }
        if (chat.getContextDecisionModel() == null)
            chat.setContextDecisionModel(profileSettings.getDefaultContextDecisionModel());
        if (chat.getToolDecisionModel() == null)
            chat.setToolDecisionModel(profileSettings.getDefaultToolDecisionModel());
        if (chat.getDecisionThreshold() == null)
            chat.setDecisionThreshold(profileSettings.getDefaultDecisionThreshold());
        if (chat.getSkillDecisionModel() == null)
            chat.setSkillDecisionModel(profileSettings.getDefaultSkillDecisionModel());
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
        ProfileSettings profileSettings = findProfileSettings(userId, profileSettingsId);
        chat.setProfileSettings(profileSettings);
        assignAvailableSystemPrompts(profileSettings, chat);
        if (chat.getContextDecisionPruning() == null) {
            chat.setContextDecisionPruning(Boolean.TRUE.equals(profileSettings.getDefaultContextDecisionPruning()));
        }
        if (chat.getToolDecisionPruning() == null) {
            chat.setToolDecisionPruning(Boolean.TRUE.equals(profileSettings.getDefaultToolDecisionPruning()));
        }
        if (chat.getSkillDecisionPruning() == null) {
            chat.setSkillDecisionPruning(Boolean.TRUE.equals(profileSettings.getDefaultSkillDecisionPruning()));
        }
        if (chat.getContextDecisionModel() == null)
            chat.setContextDecisionModel(profileSettings.getDefaultContextDecisionModel());
        if (chat.getToolDecisionModel() == null)
            chat.setToolDecisionModel(profileSettings.getDefaultToolDecisionModel());
        if (chat.getDecisionThreshold() == null)
            chat.setDecisionThreshold(profileSettings.getDefaultDecisionThreshold());
        if (chat.getSkillDecisionModel() == null)
            chat.setSkillDecisionModel(profileSettings.getDefaultSkillDecisionModel());
        return chatRepo.save(chat);
    }

    private void assignAvailableSystemPrompts(ProfileSettings profileSettings, Chat chat) {
        profileSettings.getSystemPrompts().stream()
                .filter(SystemPrompt::isAvailable)
                .forEach(prompt -> chat.getSystemPrompts().add(prompt));
    }

    @Transactional(readOnly = true)
    public List<Chat> findAll(Long userId, Long profileSettingsId) {
        findProfileSettings(userId, profileSettingsId);
        return chatRepo.findAllByProfileSettings_IdAndProfileSettings_User_Id(profileSettingsId, userId).stream()
                .peek(Chat::refreshLastCallSummary)
                .toList();
    }

    @Transactional(readOnly = true)
    public Chat findById(Long userId, Long profileSettingsId, Long id) {
        return chatRepo.findByIdAndProfileSettings_IdAndProfileSettings_User_Id(id, profileSettingsId, userId)
                .orElseThrow(() -> notFound(id));
    }

    @Transactional
    public Chat update(Long userId, Long profileSettingsId, Long id, Chat input) {
        Chat existing = findById(userId, profileSettingsId, id);
        existing.setName(input.getName());
        existing.setDescription(input.getDescription());
        existing.setPinned(input.isPinned());
        if (input.getContextDecisionPruning() != null) {
            existing.setContextDecisionPruning(input.getContextDecisionPruning());
        }
        if (input.getToolDecisionPruning() != null) {
            existing.setToolDecisionPruning(input.getToolDecisionPruning());
        }
        if (input.getSkillDecisionPruning() != null) {
            existing.setSkillDecisionPruning(input.getSkillDecisionPruning());
        }
        if (input.getContextDecisionModel() != null) existing.setContextDecisionModel(input.getContextDecisionModel());
        if (input.getToolDecisionModel() != null) existing.setToolDecisionModel(input.getToolDecisionModel());
        if (input.getDecisionThreshold() != null) existing.setDecisionThreshold(input.getDecisionThreshold());
        if (input.getSkillDecisionModel() != null) existing.setSkillDecisionModel(input.getSkillDecisionModel());
        return chatRepo.save(existing);
    }

    @Transactional
    public Chat rename(Long userId, Long profileSettingsId, Long id, String name) {
        Chat existing = findById(userId, profileSettingsId, id);
        existing.setName(name);
        return chatRepo.save(existing);
    }

    @Transactional
    public void delete(Long userId, Long profileSettingsId, Long id) {
        Chat chat = findById(userId, profileSettingsId, id);
        usageRepo.findByChat_Id(chat.getId()).ifPresent(usageRepo::delete);
        chatRepo.delete(chat);
    }

    private ProfileSettings findProfileSettings(Long userId, Long profileSettingsId) {
        return profileSettingsRepo
                .findByIdAndUser_Id(profileSettingsId, userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Profile settings not found: " + profileSettingsId));
    }

    public Chat findByExternalId(Long userId, Long profileSettingsId, String chatId) {
        int separator = chatId == null ? -1 : chatId.lastIndexOf('-');
        String databaseId = separator < 0 ? chatId : chatId.substring(separator + 1);
        try {
            return findById(userId, profileSettingsId, Long.valueOf(databaseId));
        } catch (NumberFormatException exception) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Chat not found: " + chatId);
        }
    }

    private List<AttachmentDto> parseAttachments(String metadata) {
        if (metadata == null || metadata.isBlank()) return List.of();
        try {
            return objectMapper.readValue(
                    metadata, objectMapper.getTypeFactory().constructCollectionType(List.class, AttachmentDto.class));
        } catch (Exception exception) {
            return List.of();
        }
    }

    private List<LlmMediaDto> parseMedia(String metadata) {
        if (metadata == null || metadata.isBlank()) return new java.util.ArrayList<>();
        try {
            return new java.util.ArrayList<>(objectMapper.readValue(
                    metadata, objectMapper.getTypeFactory().constructCollectionType(List.class, LlmMediaDto.class)));
        } catch (Exception exception) {
            return new java.util.ArrayList<>();
        }
    }

    private String contentType(String name) {
        if (name == null) return "application/octet-stream";
        String lower = name.toLowerCase(java.util.Locale.ROOT);
        if (lower.endsWith(".png")) return "image/png";
        if (lower.endsWith(".jpg") || lower.endsWith(".jpeg")) return "image/jpeg";
        if (lower.endsWith(".gif")) return "image/gif";
        if (lower.endsWith(".webp")) return "image/webp";
        if (lower.endsWith(".mp4")) return "video/mp4";
        if (lower.endsWith(".mp3")) return "audio/mpeg";
        if (lower.endsWith(".wav")) return "audio/wav";
        return "application/octet-stream";
    }

    private ResponseStatusException notFound(Long id) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Chat not found: " + id);
    }
}
