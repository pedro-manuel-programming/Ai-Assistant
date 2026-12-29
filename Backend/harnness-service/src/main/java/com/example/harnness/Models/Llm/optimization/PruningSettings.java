package com.example.harnness.Models.Llm.optimization;

import com.example.harnness.Models.Llm.Contracts.InferenceRequest;
import com.example.harnness.ProfileSettings.Chat.Chat;

/** Effective pruning policy. An explicit false overrides a saved true; null inherits it. */
public record PruningSettings(
        boolean tools, boolean context, boolean skills, String decisionModel, String skillModel, double threshold) {
    private static final String DEFAULT_MODEL = "typesafe/jev-1.14";
    private static final double DEFAULT_THRESHOLD = 0.50;

    public static PruningSettings resolve(InferenceRequest request, Chat chat) {
        boolean tools =
                enabled(request.pruneTools(), chat != null && Boolean.TRUE.equals(chat.getToolDecisionPruning()));
        boolean context =
                enabled(request.pruneContext(), chat != null && Boolean.TRUE.equals(chat.getContextDecisionPruning()));
        boolean skills =
                enabled(request.pruneSkills(), chat != null && Boolean.TRUE.equals(chat.getSkillDecisionPruning()));
        // A combined decision uses the tool model when both selectors are active.
        String model = null;
        if (chat != null) model = tools ? chat.getToolDecisionModel() : chat.getContextDecisionModel();
        return new PruningSettings(
                tools,
                context,
                skills,
                model == null ? DEFAULT_MODEL : model,
                chat == null ? DEFAULT_MODEL : chat.getSkillDecisionModel(),
                chat == null || chat.getDecisionThreshold() == null ? DEFAULT_THRESHOLD : chat.getDecisionThreshold());
    }

    private static boolean enabled(Boolean override, boolean saved) {
        return override == null ? saved : override;
    }
}
