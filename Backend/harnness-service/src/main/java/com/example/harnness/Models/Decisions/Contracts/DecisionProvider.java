package com.example.harnness.Models.Decisions.Contracts;

import java.util.List;
import com.example.harnness.Models.Llm.Contracts.LlmModelDto;

public interface DecisionProvider {
    DecisionResponse decide(String provider, DecisionRequest request);
    List<LlmModelDto> listModels(String provider);
}
