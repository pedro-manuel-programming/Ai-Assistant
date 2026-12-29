package com.example.harnness.Models.Llm.optimization;

import com.example.harnness.Models.Decisions.Contracts.DecisionRequest;
import com.example.harnness.Models.Decisions.Contracts.DecisionRequest.DecisionQuestion;
import com.example.harnness.Models.Decisions.Contracts.DecisionResponse.DecisionAnswer;
import com.example.harnness.Models.Decisions.DecisionsService;
import com.example.harnness.ProfileSettings.Chat.ChatHistoryDto;
import com.example.harnness.ProfileSettings.Skill.Skill;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.stereotype.Service;

/** Selects tools, conversation history and skills using the user's decision model. */
@RequiredArgsConstructor
@Slf4j
@Service
public class InferenceOptimizer {

    private static final String DECISION_PATH = "open-ai/open_router";
    private static final String QUESTION_TYPE = "noul";
    private static final String TOOL_PREFIX = "tool_";
    private static final String CONTEXT_PREFIX = "context_";
    private static final double MIN_THRESHOLD = 0.50;
    private static final double MAX_THRESHOLD = 0.95;
    private static final double SKILL_THRESHOLD = 0.60;

    private final DecisionsService decisionService;

    /** Scores enabled candidates in one request. Tool selection uses history even when context pruning is off. */
    public PruningResult prune(
            String lastUserQuestion,
            PruningSettings settings,
            Long userId,
            List<ChatHistoryDto> history,
            List<ToolCallback> tools) {
        boolean pruneTools = settings.tools();
        boolean pruneContext = settings.context();
        if (!pruneTools && !pruneContext) return new PruningResult(tools, history);

        Map<String, Object> state = new LinkedHashMap<>();
        state.put("last_user_question", lastUserQuestion);
        if (!history.isEmpty()) {
            state.put("conversation_context", history);
            state.put(
                    "context_analysis_instruction",
                    "Analyze the whole conversation context, including prior questions and answers, "
                            + "before deciding whether each tool is relevant to the current question.");
        }
        Map<String, DecisionQuestion> questions = new LinkedHashMap<>();
        if (pruneTools && tools != null && !tools.isEmpty()) {
            state.put(
                    "tool_definition_context",
                    "Analyze the whole conversation context before selecting tools. "
                            + "Select a tool only when it is relevant and necessary to answer the current question.");
            state.put(
                    "tools",
                    tools.stream()
                            .map(tool -> Map.of(
                                    "name", tool.getToolDefinition().name(),
                                    "description", tool.getToolDefinition().description()))
                            .toList());
            for (int index = 0; index < tools.size(); index++) {
                questions.put(
                        TOOL_PREFIX + index,
                        new DecisionQuestion(
                                QUESTION_TYPE,
                                "After analyzing the whole conversation context, is tool " + index
                                        + " required to answer the current question?",
                                Map.of(
                                        "true",
                                        "The tool is relevant and needed.",
                                        "false",
                                        "The tool is irrelevant.")));
            }
        }
        if (pruneContext && !history.isEmpty()) {
            state.put("history", history);
            for (int index = 0; index < history.size(); index++) {
                questions.put(
                        CONTEXT_PREFIX + index,
                        new DecisionQuestion(
                                QUESTION_TYPE,
                                "Would history block " + index + " help answer the last user question?",
                                Map.of("true", "The block is relevant.", "false", "The block is irrelevant.")));
            }
        }

        if (questions.isEmpty()) return new PruningResult(tools, history);
        double threshold = Math.max(MIN_THRESHOLD, Math.min(MAX_THRESHOLD, settings.threshold()));
        DecisionRequest request = new DecisionRequest(settings.decisionModel(), state, questions);
        Map<String, DecisionAnswer> answers =
                decisionService.decide(DECISION_PATH, request, userId).getAnswers();
        List<ToolCallback> selectedTools = pruneTools && tools != null
                ? addToolDependencies(select(tools, answers, TOOL_PREFIX, threshold), tools)
                : tools;
        List<ChatHistoryDto> selectedHistory =
                pruneContext ? select(history, answers, CONTEXT_PREFIX, threshold) : history;
        log.debug("Selected {} tools and {} history blocks", selectedTools.size(), selectedHistory.size());
        return new PruningResult(selectedTools, selectedHistory);
    }

    public record PruningResult(List<ToolCallback> tools, List<ChatHistoryDto> history) {}

    /** Keeps all skills if the user's decision service fails. */
    public List<Skill> skillPruning(String lastUserQuestion, String decisionModel, List<Skill> skills, Long userId) {
        if (skills == null || skills.isEmpty()) return List.of();
        Map<String, Object> state = new LinkedHashMap<>();
        state.put("last_user_question", lastUserQuestion);
        state.put(
                "skill_definition_context",
                "A skill is a reusable set of instructions that guides the assistant when it is relevant "
                        + "to the user's question. Select a skill only when its instructions are relevant.");
        state.put(
                "skills",
                skills.stream()
                        .map(skill -> Map.of(
                                "name",
                                skill.getName(),
                                "description",
                                skill.getDescription() == null ? "" : skill.getDescription()))
                        .toList());
        Map<String, DecisionQuestion> questions = new LinkedHashMap<>();
        for (int index = 0; index < skills.size(); index++) {
            String key = String.valueOf(index);
            questions.put(
                    key,
                    new DecisionQuestion(
                            QUESTION_TYPE,
                            "Is skill " + key
                                    + " relevant to the last user question? Select it only when its instructions are useful.",
                            Map.of("true", "The skill is relevant.", "false", "The skill is irrelevant.")));
        }
        try {
            DecisionRequest request = new DecisionRequest(decisionModel, state, questions);
            Map<String, DecisionAnswer> answers =
                    decisionService.decide(DECISION_PATH, request, userId).getAnswers();
            return select(skills, answers, "", SKILL_THRESHOLD);
        } catch (RuntimeException exception) {
            log.warn(
                    "Skill pruning failed ({}); keeping all {} skills",
                    exception.getClass().getSimpleName(),
                    skills.size());
            return skills;
        }
    }

    private static <T> List<T> select(
            List<T> candidates, Map<String, DecisionAnswer> answers, String prefix, double threshold) {
        if (answers == null) return List.of();
        List<T> selected = new ArrayList<>();
        for (int index = 0; index < candidates.size(); index++) {
            DecisionAnswer answer = answers.get(prefix + index);
            if (answer != null && answer.getNoul() != null && answer.getNoul() >= threshold) {
                selected.add(candidates.get(index));
            }
        }
        return selected;
    }

    private static List<ToolCallback> addToolDependencies(List<ToolCallback> selected, List<ToolCallback> catalog) {
        if (selected.isEmpty()) return selected;
        Set<String> names = new LinkedHashSet<>(
                selected.stream().map(tool -> tool.getToolDefinition().name()).toList());
        if (names.contains("native_list_image_models")) {
            names.add("native_generate_image");
        }
        return catalog.stream()
                .filter(tool -> names.contains(tool.getToolDefinition().name()))
                .toList();
    }
}
