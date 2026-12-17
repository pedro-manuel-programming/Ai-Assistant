package com.example.harnness.Controller;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.example.harnness.Models.Decisions.DecisionsService;
import com.example.harnness.Models.Decisions.Contracts.DecisionRequest;
import com.example.harnness.Models.Decisions.Contracts.DecisionResponse;
import com.example.harnness.Models.Llm.Contracts.LlmModelDto;
import java.util.List;

import lombok.RequiredArgsConstructor;
@RestController
@RequestMapping("/decisions")
@RequiredArgsConstructor
public class DecisionsController {

    private final DecisionsService decisionsService;

    @GetMapping("/listModels")
    public List<LlmModelDto> listModels(
            @RequestParam(defaultValue = "open-ai/open_router") String path) {
        return decisionsService.listModels(path);
    }

    /** Temporary integration endpoint; the feature will be consumed internally later. */
    @PostMapping("/test")
    public DecisionResponse test(
            @RequestParam(defaultValue = "open-ai/open_router") String path,
            @RequestBody DecisionRequest request) {
        return decisionsService.decide(path, request);
    }
}
