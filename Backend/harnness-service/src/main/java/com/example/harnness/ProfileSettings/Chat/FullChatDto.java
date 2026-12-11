package com.example.harnness.ProfileSettings.Chat;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import com.example.harnness.ProfileSettings.Chat.Call.Call;
import com.example.harnness.ProfileSettings.Chat.Response.Consumed.Consumed;
import com.example.harnness.ProfileSettings.Chat.Response.Consumed.Token.Token;
import com.example.harnness.ProfileSettings.Chat.Response.Response;
import com.example.harnness.ProfileSettings.Chat.Question.Question;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class FullChatDto {

    @NotNull
    private Long userId;

    @NotNull
    private Long profileSettingsId;

    private Long chatDbId;
    private String chatId;
    private String email;
    private Instant createdDate;

    @NotBlank
    private String name;

    private String description;

    @NotBlank
    private String questionContent;

    @Valid
    private List<CallDto> calls = new ArrayList<>();

    public static FullChatDto fromEntity(Chat chat, String email) {
        FullChatDto dto = new FullChatDto();
        dto.setChatDbId(chat.getId());
        dto.setChatId(email + "-" + chat.getId());
        dto.setEmail(email);
        dto.setName(chat.getName());
        dto.setDescription(chat.getDescription());
        dto.setCreatedDate(chat.getCreatedDate());

        for (Call call : chat.getCalls()) {
            dto.getCalls().add(CallDto.fromEntity(call));
        }
        return dto;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    public static class CallDto {
        private Long id;
        private Instant createdDate;
        private boolean hasResponse;
        private QuestionDto question;
        private ResponseDto response;

        private static CallDto fromEntity(Call call) {
            CallDto dto = new CallDto();
            dto.setId(call.getId());
            dto.setCreatedDate(call.getCreatedDate());
            dto.setHasResponse(call.isHasResponse());
            dto.setQuestion(QuestionDto.fromEntity(call.getQuestion()));
            dto.setResponse(ResponseDto.fromEntity(call.getResponse()));
            return dto;
        }
    }

    @Getter
    @Setter
    @NoArgsConstructor
    public static class QuestionDto {
        private Long id;
        private String content;

        private static QuestionDto fromEntity(Question question) {
            if (question == null) {
                return null;
            }
            QuestionDto dto = new QuestionDto();
            dto.setId(question.getId());
            dto.setContent(question.getContent());
            return dto;
        }
    }

    @Getter
    @Setter
    @NoArgsConstructor
    public static class ResponseDto {
        private Long id;
        private String content;
        private ConsumedDto consumed;

        private static ResponseDto fromEntity(Response response) {
            if (response == null) {
                return null;
            }
            ResponseDto dto = new ResponseDto();
            dto.setId(response.getId());
            dto.setContent(response.getContent());
            dto.setConsumed(ConsumedDto.fromEntity(response.getConsumed()));
            return dto;
        }
    }

    @Getter
    @Setter
    @NoArgsConstructor
    public static class ConsumedDto {
        private Long id;
        private java.math.BigDecimal totalCost;
        private List<TokenDto> tokens = new ArrayList<>();

        private static ConsumedDto fromEntity(Consumed consumed) {
            if (consumed == null) {
                return null;
            }
            ConsumedDto dto = new ConsumedDto();
            dto.setId(consumed.getId());
            dto.setTotalCost(consumed.getTotalCost());
            for (Token token : consumed.getTokens()) {
                dto.getTokens().add(TokenDto.fromEntity(token));
            }
            return dto;
        }
    }

    @Getter
    @Setter
    @NoArgsConstructor
    public static class TokenDto {
        private Long id;
        private String model;
        private boolean input;
        private String measureUnit;
        private java.math.BigDecimal amount;

        private static TokenDto fromEntity(Token token) {
            TokenDto dto = new TokenDto();
            dto.setId(token.getId());
            dto.setModel(token.getModel());
            dto.setInput(token.isInput());
            dto.setMeasureUnit(token.getMeasureUnit());
            dto.setAmount(token.getAmount());
            return dto;
        }
    }
}
