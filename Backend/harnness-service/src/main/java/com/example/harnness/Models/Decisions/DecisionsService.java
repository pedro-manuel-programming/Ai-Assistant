package com.example.harnness.Models.Decisions;

import com.example.harnness.Models.Decisions.Contracts.DecisionRequest;
import com.example.harnness.Models.Decisions.Contracts.DecisionRequest.DecisionQuestion;
import com.example.harnness.Models.Decisions.Contracts.DecisionResponse;
import com.example.harnness.Models.Llm.Contracts.LlmModelDto;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class DecisionsService {

    private final DecisionsFactory decisionsFactory;

    public List<LlmModelDto> listModels(String path) {
        return listModels(path, null);
    }

    public List<LlmModelDto> listModels(String path, Long userId) {
        String[] parts = path == null ? new String[0] : path.split("/", 2);
        if (parts.length != 2) throw new IllegalArgumentException("Decision path must use the format format/provider");
        return decisionsFactory.create(parts[0], userId).listModels(parts[1]);
    }

    public DecisionResponse decide(String path, String model, Object state, Map<String, DecisionQuestion> questions) {
        return decide(path, new DecisionRequest(model, state, questions));
    }

    public DecisionResponse decide(String path, DecisionRequest request) {
        return decide(path, request, null);
    }

    public DecisionResponse decide(String path, DecisionRequest request, Long userId) {
        if (request == null || request.model() == null || request.model().isBlank()) {
            throw new IllegalArgumentException("A decision model is required");
        }
        if (request.state() == null) {
            throw new IllegalArgumentException("Decision state is required");
        }
        if (request.questions() == null || request.questions().isEmpty()) {
            throw new IllegalArgumentException("At least one decision question is required");
        }

        String[] parts = path == null ? new String[0] : path.split("/", 2);
        if (parts.length != 2 || parts[0].isBlank() || parts[1].isBlank()) {
            throw new IllegalArgumentException("Decision path must use the format format/provider");
        }
        return decisionsFactory.create(parts[0], userId).decide(parts[1], request);
    }
}
