package com.example.harnness.Models.Decisions;

import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;

import com.example.harnness.Models.Decisions.Contracts.DecisionProvider;
import com.example.harnness.Models.Decisions.Providers.OpenRouterDecisionProvider;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class DecisionsFactory {

    private final Environment environment;

    public DecisionProvider create(String format) {
        return switch (format) {
            case "open-ai" -> new OpenRouterDecisionProvider(environment);
            default -> throw new IllegalArgumentException("Unsupported decisions API format: " + format);
        };
    }
}
