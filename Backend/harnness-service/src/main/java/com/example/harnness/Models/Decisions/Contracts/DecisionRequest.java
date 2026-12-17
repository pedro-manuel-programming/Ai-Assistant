package com.example.harnness.Models.Decisions.Contracts;

import java.util.Map;

public record DecisionRequest(
        String model,
        Object state,
        Map<String, DecisionQuestion> questions) {

    public record DecisionQuestion(
            String type,
            String instructions,
            Object criteria) {
    }
}
