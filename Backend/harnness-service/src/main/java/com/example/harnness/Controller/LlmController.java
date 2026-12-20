package com.example.harnness.Controller;

import java.util.List;
import java.util.Set;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.multipart.MultipartFile;

import com.example.harnness.Models.Llm.Contracts.LlmOptions;
import com.example.harnness.Models.Llm.Contracts.LlmResponse;
import com.example.harnness.Models.Llm.Contracts.LlmModelDto;
import com.example.harnness.Models.Llm.LlmService;
import com.example.harnness.User.UserService;

import lombok.RequiredArgsConstructor;
import reactor.core.publisher.Flux;

@RestController
@RequestMapping("/llm")
@RequiredArgsConstructor
public class LlmController {

    private final LlmService llmService;
    private final UserService userService;

    @GetMapping("/listModels")
    public List<LlmModelDto> listModels(@RequestParam String path) {
        // Return the provider's available models and their capability metadata.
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
        // Stream a model response for requests that do not belong to a specific user session.
        return llmService.call(path, model, systemPrompt, userPrompt, options);
    }

    @GetMapping(value = "/userCall", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<LlmResponse> userCall(
            Authentication authentication,
            @RequestParam(required = false) String user,
            @RequestParam String path,
            @RequestParam String model,
            @RequestParam(required = false) String systemPrompt,
            @RequestParam String userPrompt,
            @RequestParam(required = false) LlmOptions options,
            @RequestParam(required = false) String profile,
             @RequestParam(required = false) Long chatId,
             @RequestParam(required = false) Set<String> filters,
             @RequestParam(required = false) Boolean pruneContext,
             @RequestParam(required = false) Boolean pruneTools,
              @RequestParam(required = false) Boolean pruneSkills,
              @RequestHeader(value = "X-Model-Call-Id", required = false) String modelCallId
        ) {
        // Stream a user-scoped response with profile, chat, and tool-filter context.
        if (pruneSkills == null) {
            return llmService.userCall(authenticatedEmail(authentication), path, model, systemPrompt, userPrompt,
                     options, profile, chatId, filters, List.of(), pruneContext, pruneTools, null, modelCallId);
        }
        return llmService.userCall(authenticatedEmail(authentication), path, model, systemPrompt, userPrompt,
                options, profile, chatId, filters, List.of(), pruneContext, pruneTools, pruneSkills, modelCallId);
    }

    @PostMapping(value = "/userCall", consumes = MediaType.MULTIPART_FORM_DATA_VALUE,
            produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<LlmResponse> userCallMultipart(
            Authentication authentication,
            @RequestParam(required = false) String user,
            @RequestParam String path,
            @RequestParam String model,
            @RequestParam(required = false) String systemPrompt,
            @RequestParam String userPrompt,
            @RequestParam(required = false) LlmOptions options,
            @RequestParam(required = false) String profile,
             @RequestParam(required = false) Long chatId,
             @RequestParam(required = false) Set<String> filters,
              @RequestParam(required = false) Boolean pruneContext,
               @RequestParam(required = false) Boolean pruneTools,
               @RequestParam(required = false) Boolean pruneSkills,
               @RequestPart(value = "files", required = false) List<MultipartFile> files,
               @RequestHeader(value = "X-Model-Call-Id", required = false) String modelCallId) {
        // Stream a user-scoped response while forwarding uploaded files for document-capable models.
        if (pruneSkills == null) {
            return llmService.userCall(authenticatedEmail(authentication), path, model, systemPrompt, userPrompt,
                     options, profile, chatId, filters, files == null ? List.of() : files, pruneContext, pruneTools, null, modelCallId);
        }
        return llmService.userCall(authenticatedEmail(authentication), path, model, systemPrompt, userPrompt,
                options, profile, chatId, filters, files == null ? List.of() : files, pruneContext, pruneTools, pruneSkills, modelCallId);
    }

    private String authenticatedEmail(Authentication authentication) {
        if (authentication == null) {
            authentication = SecurityContextHolder.getContext().getAuthentication();
        }
        return userService.findById(Long.valueOf(authentication.getName())).getEmail();
    }
}
