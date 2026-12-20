package com.example.harnness.Models.Llm;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.example.harnness.Models.Decisions.DecisionsService;
import com.example.harnness.Models.Decisions.Contracts.DecisionResponse;
import com.example.harnness.ProfileSettings.Chat.ChatHistoryDto;
import com.example.harnness.ProfileSettings.Chat.ChatService;

import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.function.FunctionToolCallback;

class OptimaizerTest {
    private final ChatService chatService = mock(ChatService.class);
    private final DecisionsService decisionService = mock(DecisionsService.class);
    private final Optimaizer optimaizer = new Optimaizer(chatService, decisionService);

    @Test
    void combinesEnabledToolAndContextQuestionsIntoOneDecision() {
        ToolCallback tool = FunctionToolCallback.builder("demo_search", (String value) -> value)
                .description("Search demo data")
                .inputType(String.class)
                .build();
        ChatHistoryDto history = new ChatHistoryDto(
                new ChatHistoryDto.ContentDto("question", List.of()),
                new ChatHistoryDto.ContentDto("answer", List.of()));
        when(chatService.getModelHistory(1L, 2L, "chat")).thenReturn(List.of(history));
        DecisionResponse response = new DecisionResponse();
        response.setAnswers(Map.of("tool_0", answer(0.80), "context_0", answer(0.70)));
        when(decisionService.decide(eq("open-ai/open_router"), eq("decision-model"), any(), any()))
                .thenReturn(response);

        Optimaizer.PruningResult result = optimaizer.prune(
                "find it", "decision-model", 0.50, true, true, 1L, 2L, "chat", List.of(tool));

        assertThat(result.tools()).containsExactly(tool);
        assertThat(result.history()).containsExactly(history);
        verify(decisionService).decide(eq("open-ai/open_router"), eq("decision-model"), any(), any());
    }

    @Test
    void doesNotCallDecisionModelWhenBothPrunersAreDisabled() {
        Optimaizer.PruningResult result = optimaizer.prune(
                "find it", "decision-model", 0.50, false, false, 1L, 2L, "chat", List.of());

        assertThat(result.tools()).isEmpty();
        assertThat(result.history()).isEmpty();
        verify(decisionService, never()).decide(any(), any(), any(), any());
        verify(chatService, never()).getModelHistory(any(), any(), any());
    }

    private DecisionResponse.DecisionAnswer answer(double probability) {
        DecisionResponse.DecisionAnswer answer = new DecisionResponse.DecisionAnswer();
        answer.setNoul(probability);
        return answer;
    }
}
