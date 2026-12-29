package com.example.harnness.Models.Decisions.Contracts;

import com.example.harnness.Models.Llm.Contracts.LlmModelDto;
import java.util.List;

public interface DecisionProvider {
    DecisionResponse decide(String provider, DecisionRequest request);

    List<LlmModelDto> listModels(String provider);
}
