package com.example.harnness.Models.Llm.optimization;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.example.harnness.Models.Decisions.Contracts.DecisionRequest;
import com.example.harnness.Models.Decisions.Contracts.DecisionResponse;
import com.example.harnness.Models.Decisions.DecisionsService;
import com.example.harnness.Models.Llm.Contracts.InferenceRequest;
import com.example.harnness.ProfileSettings.Chat.Chat;
import com.example.harnness.ProfileSettings.Chat.ChatHistoryDto;
import com.example.harnness.ProfileSettings.Skill.Skill;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.function.FunctionToolCallback;

class InferenceOptimizerTest {
    private final DecisionsService decisionService = mock(DecisionsService.class);
    private final InferenceOptimizer optimizer = new InferenceOptimizer(decisionService);

    @Test
    void explicitFalseOverridesChatDefaultsWhileUnspecifiedFlagsInherit() {
        var chat = mock(Chat.class);
        when(chat.getToolDecisionPruning()).thenReturn(true);
        when(chat.getContextDecisionPruning()).thenReturn(true);
        when(chat.getContextDecisionModel()).thenReturn("context-model");
        when(chat.getDecisionThreshold()).thenReturn(0.75);
        var request =
                InferenceRequest.builder().pruneTools(false).pruneSkills(true).build();
        assertThat(PruningSettings.resolve(request, chat))
                .isEqualTo(new PruningSettings(false, true, true, "context-model", null, 0.75));
    }

    @Test
    void toolsOnlyPruningPreservesHistoryForPromptAssembly() {
        var history = List.of(mock(ChatHistoryDto.class));
        var tool = FunctionToolCallback.builder("demo", (String value) -> value)
                .description("Test tool")
                .inputType(String.class)
                .build();
        var response = new DecisionResponse();
        response.setAnswers(Map.of("tool_0", answer(0.1)));
        when(decisionService.decide(eq("open-ai/open_router"), any(DecisionRequest.class), eq(1L)))
                .thenReturn(response);
        var selection = optimizer.prune(
                "hello", new PruningSettings(true, false, false, "demo", null, 0.5), 1L, history, List.of(tool));
        assertThat(selection.tools()).isEmpty();
        assertThat(selection.history()).isEqualTo(history);
    }

    @Test
    void combinesEnabledToolAndContextQuestionsIntoOneDecision() {
        ToolCallback tool = FunctionToolCallback.builder("demo_search", (String value) -> value)
                .description("Search demo data")
                .inputType(String.class)
                .build();
        ChatHistoryDto history = new ChatHistoryDto(
                new ChatHistoryDto.ContentDto("question", List.of()),
                new ChatHistoryDto.ContentDto("answer", List.of()));
        DecisionResponse response = new DecisionResponse();
        response.setAnswers(Map.of("tool_0", answer(0.80), "context_0", answer(0.70)));
        when(decisionService.decide(eq("open-ai/open_router"), any(DecisionRequest.class), eq(1L)))
                .thenReturn(response);

        InferenceOptimizer.PruningResult result = optimizer.prune(
                "find it",
                new PruningSettings(true, true, false, "decision-model", null, 0.50),
                1L,
                List.of(history),
                List.of(tool));

        assertThat(result.tools()).containsExactly(tool);
        assertThat(result.history()).containsExactly(history);
        ArgumentCaptor<DecisionRequest> request = ArgumentCaptor.forClass(DecisionRequest.class);
        verify(decisionService).decide(eq("open-ai/open_router"), request.capture(), eq(1L));
        assertThat(request.getValue().model()).isEqualTo("decision-model");
        assertThat(request.getValue().questions()).containsOnlyKeys("tool_0", "context_0");
    }

    @Test
    void doesNotCallDecisionModelWhenBothPrunersAreDisabled() {
        InferenceOptimizer.PruningResult result = optimizer.prune(
                "find it",
                new PruningSettings(false, false, false, "decision-model", null, 0.50),
                1L,
                List.of(),
                List.of());

        assertThat(result.tools()).isEmpty();
        assertThat(result.history()).isEmpty();
        verifyNoInteractions(decisionService);
    }

    @Test
    void scoresSkillsForTheRequestingUserAndIncludesTheThreshold() {
        Skill search = mock(Skill.class);
        Skill translate = mock(Skill.class);
        when(search.getName()).thenReturn("search");
        when(translate.getName()).thenReturn("translate");
        DecisionResponse response = new DecisionResponse();
        response.setAnswers(Map.of("0", answer(0.60), "1", answer(0.59)));
        when(decisionService.decide(eq("open-ai/open_router"), any(DecisionRequest.class), eq(42L)))
                .thenReturn(response);

        assertThat(optimizer.skillPruning("find it", "skill-model", List.of(search, translate), 42L))
                .containsExactly(search);
        ArgumentCaptor<DecisionRequest> request = ArgumentCaptor.forClass(DecisionRequest.class);
        verify(decisionService).decide(eq("open-ai/open_router"), request.capture(), eq(42L));
        assertThat(request.getValue().model()).isEqualTo("skill-model");
        assertThat(request.getValue().questions()).containsOnlyKeys("0", "1");
    }

    private DecisionResponse.DecisionAnswer answer(double probability) {
        DecisionResponse.DecisionAnswer answer = new DecisionResponse.DecisionAnswer();
        answer.setNoul(probability);
        return answer;
    }
}
