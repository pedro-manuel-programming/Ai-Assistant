package com.example.harnness.Models.Decisions;

import com.example.harnness.Models.Decisions.Contracts.DecisionProvider;
import com.example.harnness.Models.Decisions.Providers.OpenRouterDecisionProvider;
import com.example.harnness.Models.Llm.credentials.LlmProviderCredentialService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class DecisionsFactory {

    private final LlmProviderCredentialService credentialService;

    public DecisionProvider create(String format) {
        return create(format, null);
    }

    public DecisionProvider create(String format, Long userId) {
        return switch (format) {
            case "open-ai" -> new OpenRouterDecisionProvider(credentialService, userId);
            default -> throw new IllegalArgumentException("Unsupported decisions API format: " + format);
        };
    }
}
