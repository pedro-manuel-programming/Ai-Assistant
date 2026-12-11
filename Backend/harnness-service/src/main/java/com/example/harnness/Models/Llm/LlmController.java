package com.example.harnness.Models.Llm;

import java.util.List;
import java.util.Set;
import java.util.List;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.multipart.MultipartFile;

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

    @GetMapping(value = "/userCall", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<LlmResponse> userCall(
            @RequestParam String user,
            @RequestParam String path,
            @RequestParam String model,
            @RequestParam(required = false) String systemPrompt,
            @RequestParam String userPrompt,
            @RequestParam(required = false) LlmOptions options,
            @RequestParam(required = false) String profile,
            @RequestParam(required = false) Long chatId,
            @RequestParam(required = false) Set<String> filters
        ) {
        return llmService.userCall(
                user,
                path,
                model,
                systemPrompt,
                userPrompt,
                options,
                profile,
                chatId,
                filters);
    }

    @PostMapping(value = "/userCall", consumes = MediaType.MULTIPART_FORM_DATA_VALUE,
            produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<LlmResponse> userCallMultipart(
            @RequestParam String user,
            @RequestParam String path,
            @RequestParam String model,
            @RequestParam(required = false) String systemPrompt,
            @RequestParam String userPrompt,
            @RequestParam(required = false) LlmOptions options,
            @RequestParam(required = false) String profile,
            @RequestParam(required = false) Long chatId,
            @RequestParam(required = false) Set<String> filters,
            @RequestPart(value = "files", required = false) List<MultipartFile> files) {
        return llmService.userCall(user, path, model, systemPrompt, userPrompt,
                options, profile, chatId, filters,
                files == null ? List.of() : files);
    }
}
