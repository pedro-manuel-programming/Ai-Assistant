package com.example.harnness.Tools.Native;

import java.util.Base64;
import java.util.List;
import java.util.UUID;
import java.util.Map;

import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.function.FunctionToolCallback;
import org.springframework.stereotype.Service;

import com.example.harnness.Files.FileDto;
import com.example.harnness.Files.FileStorageService;
import com.example.harnness.Models.Images.ImageService;
import com.example.harnness.Models.Llm.Contracts.LlmMediaDto;
import com.example.harnness.Models.Llm.Contracts.LlmOptions;
import com.example.harnness.Models.Llm.Contracts.LlmResponse;
import com.example.harnness.Models.Llm.Contracts.McpAppDto;
import com.example.harnness.Models.Llm.DynamicToolSession;
import com.example.harnness.Models.Llm.ToolResultStore;
import com.example.harnness.Tools.Mcp.McpAppContext;
import uk.ac.ed.ph.snuggletex.SnuggleEngine;
import uk.ac.ed.ph.snuggletex.SnuggleInput;
import uk.ac.ed.ph.snuggletex.SnuggleSession;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@RequiredArgsConstructor
@Slf4j
public class LlmExtender {

    private final ImageService imageService;
    private final FileStorageService fileStorageService;
    private final ObjectMapper objectMapper;
    private final NativeToolService nativeToolService;
    private final SearxngSearchService searxngSearchService;
    private final WebFetchService webFetchService;
    private final SnuggleEngine snuggleEngine = new SnuggleEngine();

    public ToolCallback imageGenerationTool(Long userId, Long profileSettingsId) {
        return imageGenerationTool(userId, profileSettingsId, null);
    }

    public ToolCallback imageGenerationTool(Long userId, Long profileSettingsId, McpAppContext appContext) {
        return FunctionToolCallback.builder("native_generate_image",
                        (ImageRequest request) -> generateImage(userId, profileSettingsId, request, appContext))
                .description("Generate an image for the user. Use the requested model, or use model 'default' to use the lab's configured default model. Return the generated resource URL.")
                .inputType(ImageRequest.class)
                .build();
    }

    public ToolCallback imageModelsTool() {
        return FunctionToolCallback.builder("native_list_image_models", (Void ignored) -> listImageModels())
                .description("List the available image generation models and their IDs.")
                .inputType(Void.class)
                .build();
    }

    public ToolCallback mathRenderingTool(McpAppContext appContext) {
        return FunctionToolCallback.builder("native_render_math",
                        (MathRequest request) -> renderMath(request, appContext))
                .description("Render LaTeX mathematics in the user interface. Use this for equations, formulas, or mathematical expressions that should be displayed visually.")
                .inputType(MathRequest.class)
                .build();
    }

    public ToolCallback mcpAppMetadataTool(McpAppContext appContext) {
        return FunctionToolCallback.builder("native_read_mcp_app",
                        (McpAppFileRequest request) -> readMcpApp(request, appContext))
                .description("Read MCP App metadata stored in the current lab. Use the fileName from an MCP App fileReference only when the app metadata is needed to answer the user.")
                .inputType(McpAppFileRequest.class)
                .build();
    }

    public ToolCallback searxngSearchTool() {
        return searxngSearchTool(null);
    }

    public ToolCallback searxngSearchTool(String modelCallId) {
        return FunctionToolCallback.builder("native_search_web",
                        (SearxngSearchService.SearchRequest request) -> searxngSearchService.search(request, modelCallId))
                .description("Search current information. Set categories (for example news), language, page, limit (minimum 20, maximum 100), timeRange (day/week/month/year), optional comma-separated engines, safeSearch (0-2), and rss (true to use SearXNG RSS output, false for JSON search). RSS mode provides feed-style publication dates. The search automatically fetches additional pages, removes duplicate URLs across this model request, and fills the requested number with valid results when available.")
                .inputType(SearxngSearchService.SearchRequest.class)
                .build();
    }

    public ToolCallback webFetchTool() {
        return FunctionToolCallback.builder("native_web_fetch",
                        (WebFetchService.WebFetchRequest request) -> webFetchService.fetch(request))
                .description("Internet research: use webfetch to search Google by fetching https://www.google.com/search?q=your+search+query, then review the returned content. You MUST fetch the most relevant links from the results and read their contents thoroughly instead of relying on search-result summaries. Follow relevant links found in fetched pages and recursively fetch them until you have enough information. Parameters: url is the exact public HTTP(S) page to fetch; responseMode=ai (default) runs the page through Crawl4AI and BM25 for a concise model-ready response, while responseMode=raw returns the document directly; format=text returns cleaned readable text, format=html returns raw HTML, and format=json returns raw JSON; timeout is the network timeout in seconds from 1 to 60, default 15. Text responses are capped at 12000 characters.")
                .inputType(WebFetchService.WebFetchRequest.class)
                .build();
    }

    public ToolCallback listToolsTool(DynamicToolSession session) {
        return FunctionToolCallback.builder("native_list_tools", (Void ignored) -> serialize(session.list()))
                .description("List MCP tools available in the current lab. Returns only each exact tool name, description, and whether it is loaded. Use native_load_tools with exact names before calling an MCP tool.")
                .inputType(Void.class)
                .build();
    }

    public ToolCallback loadToolsTool(DynamicToolSession session) {
        return FunctionToolCallback.builder("native_load_tools",
                        (LoadToolsRequest request) -> serialize(session.load(request == null ? null : request.toolNames())))
                .description("Load one or more MCP tools by exact name. Loaded tools become available on the next model step. Call native_list_tools first when the exact names are unknown.")
                .inputType(LoadToolsRequest.class)
                .build();
    }

    public ToolCallback getToolResultTool(ToolResultStore resultStore) {
        return FunctionToolCallback.builder("native_get_tool_result",
                        (ToolResultRequest request) -> getToolResult(resultStore, request))
                .description("Retrieve an earlier tool response by its short reference ID when a prior tool result was compacted. Provide the exact ID from the tool-result-reference. Use this only when the earlier result is needed again.")
                .inputType(ToolResultRequest.class)
                .build();
    }

    private String getToolResult(ToolResultStore resultStore, ToolResultRequest request) {
        if (request == null || request.id() == null || request.id().isBlank()) {
            throw new IllegalArgumentException("A tool result reference ID is required");
        }
        String result = resultStore.get(request.id());
        if (result == null) {
            log.warn("Tool result reference miss id={}", request.id());
            throw new IllegalArgumentException("Tool result reference not found or expired");
        }
        log.info("Tool result reference hit id={} characters={}", request.id(), result.length());
        return result;
    }

    private String listImageModels() {
        try {
            return objectMapper.writeValueAsString(imageService.listModels("open-ai/open_router"));
        } catch (JacksonException exception) {
            throw new IllegalStateException("Unable to serialize image models", exception);
        }
    }

    private String serialize(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JacksonException exception) {
            throw new IllegalStateException("Unable to serialize native tool response", exception);
        }
    }

    private String readMcpApp(McpAppFileRequest request, McpAppContext appContext) {
        if (appContext == null || request == null || request.fileName() == null || request.fileName().isBlank()) {
            throw new IllegalArgumentException("An MCP App fileName is required");
        }
        try {
            return fileStorageService.load(appContext.userId(), appContext.labId(), request.fileName()).getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        } catch (java.io.IOException exception) {
            throw new IllegalArgumentException("Unable to read MCP App metadata", exception);
        }
    }

    public List<NativeToolDto> listTools(Long userId, Long profileSettingsId) {
        DynamicToolSession session = new DynamicToolSession(List.of());
        return List.of(
                        imageGenerationTool(userId, profileSettingsId).getToolDefinition(),
                        imageModelsTool().getToolDefinition(),
                        mathRenderingTool(null).getToolDefinition(),
                        mcpAppMetadataTool(null).getToolDefinition(),
                        webFetchTool().getToolDefinition(),
                        listToolsTool(session).getToolDefinition(),
                        loadToolsTool(session).getToolDefinition())
                .stream()
                .map(definition -> new NativeToolDto(definition.name(), definition.description()))
                .toList();
    }

    private String renderMath(MathRequest request, McpAppContext appContext) {
        if (request == null || request.latex() == null || request.latex().isBlank()) {
            throw new IllegalArgumentException("LaTeX input is required");
        }
        try {
            String latex = normalizeMathInput(request.latex());
            SnuggleSession session = snuggleEngine.createSession();
            if (!session.parseInput(new SnuggleInput(latex))) {
                throw new IllegalArgumentException("Invalid LaTeX input: " + session.getErrors());
            }
            String html = styleMathPage(session.buildXMLString());
            String result = "Mathematics rendered successfully.";
            if (appContext != null) {
                appContext.set(new McpAppDto(
                        null, null, "native", "native_render_math", "ui://native/render-math",
                        "text/html", html, null, result, Map.of("renderer", "SnuggleTeX")),
                        "native", "native_render_math", latex, result);
            }
            return result;
        } catch (Exception exception) {
            throw new IllegalArgumentException("Unable to render LaTeX", exception);
        }
    }

    private String normalizeMathInput(String value) {
        String latex = value.trim();
        if (latex.contains("\\[") || latex.contains("\\(") || latex.contains("$$")
                || latex.contains("$") || latex.contains("\\begin{")) return latex;
        return "\\[" + latex + "\\]";
    }

    private String styleMathPage(String html) {
        return "<!doctype html><html><head><meta charset=\"utf-8\"><style>html,body{background:transparent!important;color:#e5e7eb!important;}body{margin:0;padding:1rem;font-family:system-ui,sans-serif;white-space:pre-wrap;}math{color:inherit;}</style></head><body>"
                + html + "</body></html>";
    }

    private String generateImage(Long userId, Long profileSettingsId, ImageRequest request, McpAppContext appContext) {
        if (request == null || request.prompt() == null || request.prompt().isBlank()) {
            throw new IllegalArgumentException("An image prompt is required");
        }
        String model = request.model();
        if (model == null || model.isBlank() || "default".equalsIgnoreCase(model)) {
            model = nativeToolService.defaultModel(profileSettingsId, "native_generate_image");
        }

        LlmOptions options = new LlmOptions();
        options.setModel(model);
        options.setOutputModalities(List.of("image"));
        LlmResponse response = imageService.generate(
                        "open-ai/open_router",
                        request.prompt(),
                        options,
                        List.of())
                .collectList()
                .blockOptional()
                .orElse(List.of())
                .stream()
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Image generation returned no response"));

        List<LlmMediaDto> media = response.getMedia().stream()
                .map(item -> persist(userId, profileSettingsId, item))
                .toList();
        if (appContext != null) appContext.addMedia(media);
        try {
            return objectMapper.writeValueAsString(media);
        } catch (JacksonException exception) {
            throw new IllegalStateException("Unable to serialize generated image resources", exception);
        }
    }

    private LlmMediaDto persist(Long userId, Long profileSettingsId, LlmMediaDto media) {
        if (media.getData() == null || !media.getData().startsWith("data:")) return media;
        int separator = media.getData().indexOf(',');
        String header = media.getData().substring(5, separator);
        String contentType = header.split(";", 2)[0];
        byte[] data = Base64.getDecoder().decode(media.getData().substring(separator + 1));
        String extension = contentType.substring(contentType.indexOf('/') + 1).replaceAll("[^a-zA-Z0-9]", "");
        FileDto file = fileStorageService.storeGenerated(
                userId,
                profileSettingsId,
                "native-generated-" + UUID.randomUUID().toString().substring(0, 8) + "." + extension,
                contentType,
                data);
        return new LlmMediaDto(contentType, null, file.downloaderUrl(), file.name());
    }

    public record LoadToolsRequest(List<String> toolNames) {}

    public record ImageRequest(String prompt, String model) {
    }

    public record MathRequest(String latex) {
    }

    public record McpAppFileRequest(String fileName) {
    }

    public record ToolResultRequest(String id) {
    }
}
