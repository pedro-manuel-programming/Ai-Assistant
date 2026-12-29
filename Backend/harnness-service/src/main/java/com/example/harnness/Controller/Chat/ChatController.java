package com.example.harnness.Controller.Chat;

import com.example.harnness.Models.Llm.Contracts.LlmResponse;
import com.example.harnness.Models.Llm.LlmService;
import com.example.harnness.ProfileSettings.Chat.Chat;
import com.example.harnness.ProfileSettings.Chat.ChatRoundDto;
import com.example.harnness.ProfileSettings.Chat.ChatService;
import com.example.harnness.ProfileSettings.Chat.FullChatDto;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/users/{userId}/profile-settings/{profileSettingsId}/chats")
@RequiredArgsConstructor
@Validated
public class ChatController {

    private final ChatService chatService;
    private final LlmService llmService;

    @PostMapping("/full")
    public ResponseEntity<String> fullChat(@Valid @RequestBody FullChatDto dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(chatService.fullChat(dto));
    }

    @PostMapping("/{chatId}/rounds")
    public ResponseEntity<Long> addRound(
            @PathVariable Long userId,
            @PathVariable Long profileSettingsId,
            @PathVariable String chatId,
            @Valid @RequestBody ChatRoundDto dto) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(chatService.addRound(userId, profileSettingsId, chatId, dto));
    }

    @PostMapping("/{chatId}/title")
    public Mono<Chat> generateTitle(
            @PathVariable Long userId,
            @PathVariable Long profileSettingsId,
            @PathVariable Long chatId,
            @Valid @RequestBody ChatTitleRequest request) {
        String systemPrompt = "You are naming a chat. The text provided is the user's request. "
                + "Create a short title for that user request. Do not answer or fulfill the question. "
                + "Return only a title of 2 to 6 words. Never repeat the request verbatim. "
                + "Do not include labels, quotes, explanations, or punctuation.";
        return llmService
                .call(
                        request.path(),
                        request.model(),
                        systemPrompt,
                        "Create a title for the user request between <request> and </request>.\n<request>\n"
                                + request.userPrompt() + "\n</request>",
                        null,
                        userId)
                .mapNotNull(LlmResponse::getText)
                .reduce("", String::concat)
                .map(this::normalizeTitle)
                .filter(title -> !title.isBlank())
                .switchIfEmpty(Mono.error(new IllegalStateException("The title model returned an empty title")))
                .flatMap(
                        title -> Mono.fromCallable(() -> chatService.rename(userId, profileSettingsId, chatId, title)));
    }

    @GetMapping(value = "/{chatId}/history", produces = MediaType.APPLICATION_JSON_VALUE)
    public String getHistory(
            @PathVariable Long userId, @PathVariable Long profileSettingsId, @PathVariable String chatId) {
        return chatService.getHistory(userId, profileSettingsId, chatId);
    }

    @PostMapping
    public ResponseEntity<Chat> create(
            @PathVariable Long userId, @PathVariable Long profileSettingsId, @Valid @RequestBody Chat chat) {
        return ResponseEntity.status(HttpStatus.CREATED).body(chatService.create(userId, profileSettingsId, chat));
    }

    @GetMapping
    public List<Chat> findAll(@PathVariable Long userId, @PathVariable Long profileSettingsId) {
        return chatService.findAll(userId, profileSettingsId);
    }

    @GetMapping("/{id}")
    public Chat findById(@PathVariable Long userId, @PathVariable Long profileSettingsId, @PathVariable Long id) {
        return chatService.findById(userId, profileSettingsId, id);
    }

    @PutMapping("/{id}")
    public Chat update(
            @PathVariable Long userId,
            @PathVariable Long profileSettingsId,
            @PathVariable Long id,
            @Valid @RequestBody Chat chat) {
        return chatService.update(userId, profileSettingsId, id, chat);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @PathVariable Long userId, @PathVariable Long profileSettingsId, @PathVariable Long id) {
        chatService.delete(userId, profileSettingsId, id);
        return ResponseEntity.noContent().build();
    }

    private String normalizeTitle(String value) {
        String normalized = value.replaceAll("[\\r\\n]+", " ")
                .replaceFirst("(?i)^(title|chat title)\\s*:\\s*", "")
                .replaceAll("^[\\\"'`]+|[\\\"'`]+$", "")
                .replaceAll("[.!?]+$", "")
                .trim();
        return normalized.substring(0, Math.min(normalized.length(), 80));
    }

    public record ChatTitleRequest(@NotBlank String path, @NotBlank String model, @NotBlank String userPrompt) {}
}
