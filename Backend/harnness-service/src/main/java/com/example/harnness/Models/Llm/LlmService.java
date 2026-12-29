package com.example.harnness.Models.Llm;

import com.example.harnness.Files.FileStorageService;
import com.example.harnness.Models.Images.ImageService;
import com.example.harnness.Models.Llm.Advisor.ToolResultCompactingAdvisor;
import com.example.harnness.Models.Llm.Contracts.InferenceRequest;
import com.example.harnness.Models.Llm.Contracts.LlmMediaDto;
import com.example.harnness.Models.Llm.Contracts.LlmModelDto;
import com.example.harnness.Models.Llm.Contracts.LlmOptions;
import com.example.harnness.Models.Llm.Contracts.LlmResponse;
import com.example.harnness.Models.Llm.Security.Guardrails;
import com.example.harnness.Models.Llm.capabilities.ModelCapabilityService;
import com.example.harnness.Models.Llm.capabilities.ProviderPath;
import com.example.harnness.Models.Llm.context.PromptService;
import com.example.harnness.Models.Llm.media.MediaService;
import com.example.harnness.Models.Llm.optimization.InferenceOptimizer;
import com.example.harnness.Models.Llm.optimization.PruningSettings;
import com.example.harnness.ProfileSettings.Chat.ChatHistoryDto;
import com.example.harnness.ProfileSettings.Chat.ChatService;
import com.example.harnness.ProfileSettings.ProfileSettingsService;
import com.example.harnness.ProfileSettings.Skill.Skill;
import com.example.harnness.ProfileSettings.Skill.SkillService;
import com.example.harnness.ProfileSettings.SystemPrompt.SystemPromptService;
import com.example.harnness.Tools.Mcp.McpAppContext;
import com.example.harnness.Tools.Mcp.Status.McpRuntimeService;
import com.example.harnness.Tools.Native.CommandTools;
import com.example.harnness.Tools.Native.NativeToolOrchestrator;
import com.example.harnness.User.UserService;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.advisor.api.Advisor;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Flux;
import tools.jackson.databind.ObjectMapper;

/** Coordinates inference. Provider adapters own authentication with the upstream API and streaming. */
@Service
@RequiredArgsConstructor
@Slf4j
public class LlmService {
    private static final String NATIVE_PREFIX = "native_";
    private static final Pattern MARKDOWN_IMAGE = Pattern.compile("!\\[[^]]*]\\(([^)\\s]+)(?:\\s+[^)]*)?\\)");
    private final LlmFactory llmFactory;
    private final ModelCapabilityService capabilities;
    private final McpRuntimeService mcpRuntimeService;
    private final ChatService chatService;
    private final UserService userService;
    private final ProfileSettingsService profileSettingsService;
    private final ObjectMapper objectMapper;
    private final FileStorageService fileStorageService;
    private final ImageService imageService;
    private final InferenceOptimizer optimizer;
    private final Guardrails guardrails;
    private final NativeToolOrchestrator nativeToolOrchestrator;
    private final SkillService skillService;
    private final SystemPromptService systemPrompts;
    private final PromptService prompts;
    private final MediaService mediaService;
    private final CommandTools commandTools;

    /** Include the route so clients can distinguish identical model IDs across providers. */
    public List<LlmModelDto> listModels(String providerPath, Long userId) {
        var route = ProviderPath.parse(providerPath);
        return llmFactory.create(route.format(), userId).list(route.provider()).stream()
                .map(model -> model.withProvider(providerPath))
                .toList();
    }

    /** Run a standalone prompt without profile tools, skills or chat history. */
    public Flux<LlmResponse> call(
            String providerPath,
            String model,
            String systemPrompt,
            String userPrompt,
            LlmOptions options,
            Long userId) {
        var route = ProviderPath.parse(providerPath);
        options = prepareModelOptions(options, model);
        var outputs = options.getOutputModalities();
        if ("chatgpt".equals(route.format())
                && outputs != null
                && outputs.stream().anyMatch(m -> !"text".equals(m))) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "ChatGPT currently supports text output only in Harnness");
        }
        capabilities.applyOutputDefaults(providerPath, model, options, userId);
        String prompt = prompts.addRuntimeContext(userPrompt);
        if (isImageRequest(options)) return imageService.generate(providerPath, prompt, options, List.of(), userId);
        capabilities.validateTextOutput(providerPath, model, userId);
        return llmFactory
                .create(route.format(), userId)
                .call(
                        route.provider(),
                        prompts.createSystemPrompt(null, null, systemPrompt),
                        prompt,
                        options,
                        null,
                        null,
                        List.of());
    }

    /** Stream a scoped inference using the authenticated ID, never a client-supplied identity. */
    public Flux<LlmResponse> userCall(Long userId, InferenceRequest request) {
        var route = ProviderPath.parse(request.providerPath());
        log.info(
                "Starting inference: callId={}, userId={}, provider={}, model={}",
                request.modelCallId(),
                userId,
                route,
                request.model());
        var options = prepareModelOptions(request.options(), request.model());
        validateRequest(userId, request, options);
        var context = loadInferenceContext(userId, request);
        var selected =
                optimizer.prune(request.userPrompt(), context.pruning(), userId, context.history(), context.tools());
        var skills = context.pruning().skills()
                ? optimizer.skillPruning(request.userPrompt(), context.pruning().skillModel(), context.skills(), userId)
                : context.skills();
        var prompt = prompts.prepareUserPrompt(request, selected.history());
        String commandContext = commandTools.contextFor(userId, context.profileId());
        if (!commandContext.isBlank())
            prompt = prompt + "\n\n<Command-Context>\n" + commandContext + "</Command-Context>";
        var media = mediaService.prepareMedia(
                request.providerPath(),
                request.model(),
                userId,
                context.profileId(),
                request.inputMediaUrls(),
                request.files());

        if (isImageRequest(options)) {
            return imageService
                    .generate(request.providerPath(), prompt, options, media, userId)
                    .map(item -> mediaService.persistMedia(item, userId, context.profileId()));
        }

        String system = prompts.createSystemPrompt(userId, context.profileId(), context.systemPrompt(), skills);
        var tools = prepareTools(context, selected.tools(), system);
        return llmFactory
                .create(route.format(), userId)
                .call(
                        route.provider(),
                        system,
                        prompt,
                        options,
                        tools.advisors(),
                        tools.callbacks(),
                        media,
                        request.files())
                .map(item -> mediaService.persistMedia(item, userId, context.profileId()))
                .map(item -> withContextOutput(item, context.mcpAppContext()))
                .map(LlmService::normalizeImageSyntax);
    }

    private static LlmResponse normalizeImageSyntax(LlmResponse response) {
        if (response.getText() == null || response.getText().isBlank()) return response;
        Matcher matcher = MARKDOWN_IMAGE.matcher(response.getText());
        StringBuffer normalized = new StringBuffer();
        while (matcher.find()) {
            matcher.appendReplacement(
                    normalized, Matcher.quoteReplacement("<ai-render-img url=\"" + matcher.group(1) + "\"/>"));
        }
        matcher.appendTail(normalized);
        response.setText(normalized.toString());
        return response;
    }

    private static LlmOptions prepareModelOptions(LlmOptions supplied, String model) {
        var options = supplied == null ? new LlmOptions() : supplied;
        options.setModel(model);
        if (options.getTemperature() == null) options.setTemperature(0.2f);
        return options;
    }

    private static boolean isImageRequest(LlmOptions options) {
        return options.getOutputModalities() != null
                && options.getOutputModalities().stream().anyMatch("image"::equalsIgnoreCase);
    }

    private void validateRequest(Long userId, InferenceRequest request, LlmOptions options) {
        if (request.includesHistory() && (request.profile() == null || request.chatId() == null)) {
            throw new IllegalArgumentException("profile and chatId are required when using the full-chat filter");
        }
        if (!isImageRequest(options)) capabilities.validateTextOutput(request.providerPath(), request.model(), userId);
        capabilities.validate(
                request.providerPath(),
                request.model(),
                request.files().stream().map(mediaService::resolveFileModality).toList(),
                userId);
    }

    private record InferenceContext(
            Long profileId,
            String systemPrompt,
            McpAppContext mcpAppContext,
            boolean supportsTools,
            List<ToolCallback> tools,
            List<Skill> skills,
            PruningSettings pruning,
            List<ChatHistoryDto> history) {}

    /** Resolve ownership once and share a single history snapshot between selection and prompt assembly. */
    private InferenceContext loadInferenceContext(Long userId, InferenceRequest request) {
        String email = userService.findById(userId).getEmail();
        String profile = request.profile();
        Long profileId = profile == null
                ? null
                : profileSettingsService.findByUserAndName(userId, profile).getId();
        var chat = profileId == null || request.chatId() == null
                ? null
                : chatService.findByExternalId(userId, profileId, email + "-" + request.chatId());
        var pruning = PruningSettings.resolve(request, chat);
        log.debug("Pruning: tools={}, context={}, skills={}", pruning.tools(), pruning.context(), pruning.skills());
        boolean needsHistory = request.includesHistory() || pruning.context() || pruning.tools();
        List<ChatHistoryDto> history = needsHistory && chat != null ? chatService.getModelHistory(chat) : List.of();
        List<Skill> skills = profileId == null ? List.of() : skillService.findForModel(userId, profileId, profile);
        var appContext = new McpAppContext(email, userId, profileId, fileStorageService, objectMapper);
        boolean supportsTools = capabilities.supportsTools(request.providerPath(), request.model(), userId);
        List<ToolCallback> tools = supportsTools
                ? mcpRuntimeService.getToolsForProfile(email, profile, appContext, request.modelCallId())
                : List.of();
        String systemPrompt = chat == null
                ? request.systemPrompt()
                : systemPrompts.forModel(userId, profileId, chat.getId(), request.systemPrompt());
        return new InferenceContext(
                profileId, systemPrompt, appContext, supportsTools, tools, skills, pruning, history);
    }

    private record ToolSetup(List<ToolCallback> callbacks, List<Advisor> advisors) {}

    /** Keep the full catalog available for dynamic loading even when the initial selection is pruned. */
    private ToolSetup prepareTools(InferenceContext context, List<ToolCallback> selected, String system) {
        if (!context.supportsTools()) return new ToolSetup(List.of(), List.of());
        var nativeTools = context.tools().stream().filter(LlmService::isNative).toList();
        var externalTools =
                context.tools().stream().filter(tool -> !isNative(tool)).toList();
        var catalog = new ArrayList<>(nativeTools);
        catalog.addAll(guardrails.wrapTools(externalTools, system));
        var session = new DynamicToolSession(catalog, guardrails.wrapTools(selected, system));
        var results = new ToolResultStore();
        List<ToolCallback> alwaysPresent = new ArrayList<>();
        if (!context.pruning().tools()) alwaysPresent.addAll(nativeTools);
        alwaysPresent.addAll(nativeToolOrchestrator.sessionTools(
                session, results, context.mcpAppContext().userId(), context.profileId()));
        session.setAlwaysPresent(alwaysPresent);
        return new ToolSetup(session.snapshot(), List.of(new ToolResultCompactingAdvisor(session, results)));
    }

    private static boolean isNative(ToolCallback tool) {
        return tool.getToolDefinition().name().startsWith(NATIVE_PREFIX);
    }

    /** Drain each tool output once, on the next response chunk. */
    private LlmResponse withContextOutput(LlmResponse response, McpAppContext context) {
        var apps = context.takeAll();
        if (!apps.isEmpty()) {
            response.setMcp_apps(apps);
            response.setMcp_app(apps.get(0));
        }
        var generated = context.takeMedia();
        if (!generated.isEmpty()) {
            List<LlmMediaDto> media = new ArrayList<>(response.getMedia());
            media.addAll(generated);
            response.setMedia(media);
        }
        return response;
    }
}
