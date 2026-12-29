package com.example.harnness.Controller.Inference;

import com.example.harnness.Models.Llm.Contracts.InferenceRequest;
import com.example.harnness.Models.Llm.Contracts.LlmModelDto;
import com.example.harnness.Models.Llm.Contracts.LlmOptions;
import com.example.harnness.Models.Llm.Contracts.LlmResponse;
import com.example.harnness.Models.Llm.LlmService;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import reactor.core.publisher.Flux;

/** The optional legacy user parameter never determines the caller's identity. */
@RestController
@RequestMapping("/llm")
@RequiredArgsConstructor
public class LlmController {

    private final LlmService llmService;

    // Stream a model response for requests that do not belong to a specific user session.
    @GetMapping(value = "/call", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<LlmResponse> call(
            @RequestParam String path,
            @RequestParam String model,
            @RequestParam(required = false) String systemPrompt,
            @RequestParam String userPrompt,
            @RequestParam(required = false) LlmOptions options) {

        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        Long userId = authentication == null ? null : Long.valueOf(authentication.getName());
        return llmService.call(path, model, systemPrompt, userPrompt, options, userId);
    }

    /**
     * Handles an authenticated user-scoped inference request without binary uploads.
     *
     * This endpoint receives text, provider options, profile and chat context,
     * pruning preferences, and references to previously stored media. It is
     * used for the normal lightweight chat path and streams the model response
     * back to the client as server-sent events. Requests that include new files
     * use the multipart POST endpoint below instead.
     */
    @GetMapping(value = "/userCall", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<LlmResponse> userCall(
            Authentication authentication,
            @RequestParam(required = false) String user,
            @RequestParam String path,
            @RequestParam String model,
            @RequestParam(required = false) String systemPrompt,
            @RequestParam String userPrompt,
            @RequestParam(required = false) LlmOptions options,
            @RequestParam(required = false) List<String> outputModalities,
            @RequestParam(required = false) String profile,
            @RequestParam(required = false) Long chatId,
            @RequestParam(required = false) Set<String> filters,
            @RequestParam(required = false) Boolean pruneContext,
            @RequestParam(required = false) Boolean pruneTools,
            @RequestParam(required = false) List<String> inputMediaUrls,
            @RequestParam(required = false) Boolean pruneSkills,
            @RequestHeader(value = "X-Model-Call-Id", required = false) String modelCallId) {
        return llmService.userCall(
                authenticatedUserId(authentication),
                InferenceRequest.builder()
                        .providerPath(path)
                        .model(model)
                        .systemPrompt(systemPrompt)
                        .userPrompt(userPrompt)
                        .options(withOutputModalities(options, outputModalities))
                        .profile(profile)
                        .chatId(chatId)
                        .filters(filters)
                        .pruneContext(pruneContext)
                        .pruneTools(pruneTools)
                        .pruneSkills(pruneSkills)
                        .modelCallId(modelCallId)
                        .inputMediaUrls(inputMediaUrls)
                        .build());
    }

    /**
     * Handles authenticated, user-scoped inference requests that include file uploads.
     *
     * This endpoint is separate from the regular GET user-call endpoint because
     * uploaded images, documents, audio, or other attachments must be received
     * as multipart form data. It forwards the text request, provider options,
     * chat/profile context, pruning settings, media references, and uploaded
     * files to the LLM service, which streams the provider response back to the
     * client as server-sent events.
     */
    @PostMapping(
            value = "/userCall",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE,
            produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<LlmResponse> userCallMultipart(
            Authentication authentication,
            @RequestParam(required = false) String user,
            @RequestParam String path,
            @RequestParam String model,
            @RequestParam(required = false) String systemPrompt,
            @RequestParam String userPrompt,
            @RequestParam(required = false) LlmOptions options,
            @RequestParam(required = false) List<String> outputModalities,
            @RequestParam(required = false) String profile,
            @RequestParam(required = false) Long chatId,
            @RequestParam(required = false) Set<String> filters,
            @RequestParam(required = false) Boolean pruneContext,
            @RequestParam(required = false) Boolean pruneTools,
            @RequestParam(required = false) List<String> inputMediaUrls,
            @RequestParam(required = false) Boolean pruneSkills,
            @RequestPart(value = "files", required = false) List<MultipartFile> files,
            @RequestHeader(value = "X-Model-Call-Id", required = false) String modelCallId) {

        return llmService.userCall(
                authenticatedUserId(authentication),
                InferenceRequest.builder()
                        .providerPath(path)
                        .model(model)
                        .systemPrompt(systemPrompt)
                        .userPrompt(userPrompt)
                        .options(withOutputModalities(options, outputModalities))
                        .profile(profile)
                        .chatId(chatId)
                        .filters(filters)
                        .files(files)
                        .pruneContext(pruneContext)
                        .pruneTools(pruneTools)
                        .pruneSkills(pruneSkills)
                        .modelCallId(modelCallId)
                        .inputMediaUrls(inputMediaUrls)
                        .build());
    }

    // The list controller will be improved in the future. it will be able to filted by model type
    // (LLm,Decicion,Image,etc)

    // Return the provider's available models and their capability metadata.
    @GetMapping("/listModels")
    public List<LlmModelDto> listModels(@RequestParam String path) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        Long userId = authentication == null ? null : Long.valueOf(authentication.getName());
        return llmService.listModels(path, userId);
    }

    private Long authenticatedUserId(Authentication authentication) {
        if (authentication == null) {
            authentication = SecurityContextHolder.getContext().getAuthentication();
        }
        return Long.valueOf(authentication.getName());
    }

    /**
     * Merges output-modality query parameters into the provider options.
     *
     * It preserves the existing options object when no modalities were sent,
     * creates an options object when necessary, and returns the object that
     * the LLM service should pass to the selected provider.
     */
    private LlmOptions withOutputModalities(LlmOptions options, List<String> outputModalities) {
        // Keep the original options object unchanged when the request did not
        // specify output modalities.
        if (outputModalities == null || outputModalities.isEmpty()) return options;

        // Reuse the supplied options when present; otherwise create the options
        // object needed to carry the request's output modality values.
        LlmOptions resolved = options == null ? new LlmOptions() : options;

        // Copy the HTTP query values into the options object consumed by the
        // provider implementation.
        resolved.setOutputModalities(outputModalities);
        return resolved;
    }
}
