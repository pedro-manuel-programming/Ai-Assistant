package com.example.harnness.Models.Llm;

import java.util.List;

import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.example.harnness.Models.Llm.Contracts.LlmOptions;
import com.example.harnness.Models.Llm.Contracts.LlmResponse;

import lombok.RequiredArgsConstructor;
import reactor.core.publisher.Flux;

@RestController
@RequestMapping("/llm")
@RequiredArgsConstructor
public class LlmController {

    private final LlmService llmService;

    @GetMapping("/listModels")
    public List<String> listModels(@RequestParam String path) {
        return llmService.listModels(path);
    }

    @GetMapping(value = "/call", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<LlmResponse> call(
            @RequestParam String path,
            @RequestParam String model,
            @RequestParam(required = false) String systemPrompt,
            @RequestParam String userPrompt,
            @RequestParam(required = false) LlmOptions options
        ) {
        return llmService.call(path, model, systemPrompt, userPrompt, options);
    }
}
