package com.example.harnness.Tools.Native;

import com.example.harnness.ProfileSettings.ProfileSettings;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class NativeToolService {

    private static final String IMAGE_TOOL = "native_generate_image";
    private static final String IMAGE_MODELS_TOOL = "native_list_image_models";
    private static final String MATH_TOOL = "native_render_math";
    private static final String MCP_APP_TOOL = "native_read_mcp_app";
    private static final String SEARCH_TOOL = "native_search_web";
    private static final String IMAGE_SEARCH_TOOL = "native_search_images";
    private static final String VIDEO_SEARCH_TOOL = "native_search_videos";
    private static final String FETCH_TOOL = "native_web_fetch";
    private static final String LIST_TOOLS_TOOL = "native_list_tools";
    private static final String LOAD_TOOLS_TOOL = "native_load_tools";
    private static final String LIST_FILES_TOOL = "native_list_files";
    private static final String READ_FILE_TOOL = "native_read_file";

    private final NativeToolRepo nativeToolRepo;

    @Transactional
    public List<NativeToolDto> ensureDefaults(ProfileSettings profile) {
        NativeTool imageTool = nativeToolRepo
                .findByProfileSettings_IdAndName(profile.getId(), IMAGE_TOOL)
                .orElseGet(() -> createImageTool(profile));
        NativeTool modelsTool = nativeToolRepo
                .findByProfileSettings_IdAndName(profile.getId(), IMAGE_MODELS_TOOL)
                .orElseGet(() -> createModelsTool(profile));
        NativeTool mathTool = nativeToolRepo
                .findByProfileSettings_IdAndName(profile.getId(), MATH_TOOL)
                .orElseGet(() -> createMathTool(profile));
        NativeTool appTool = nativeToolRepo
                .findByProfileSettings_IdAndName(profile.getId(), MCP_APP_TOOL)
                .orElseGet(() -> createMcpAppTool(profile));
        NativeTool searchTool = nativeToolRepo
                .findByProfileSettings_IdAndName(profile.getId(), SEARCH_TOOL)
                .orElseGet(() -> createSearchTool(profile));
        searchTool.setDescription(
                "Find compact web result candidates through OpenSERP with automatic Google, Bing, and DuckDuckGo fallback. Use native_web_fetch to read a selected URL.");
        removeParameter(searchTool, "engines");
        ensureParameter(searchTool, "limit");
        removeParameter(searchTool, "timeRange");
        NativeTool imageSearchTool = nativeToolRepo
                .findByProfileSettings_IdAndName(profile.getId(), IMAGE_SEARCH_TOOL)
                .orElseGet(() -> createImageSearchTool(profile));
        NativeTool videoSearchTool = nativeToolRepo
                .findByProfileSettings_IdAndName(profile.getId(), VIDEO_SEARCH_TOOL)
                .orElseGet(() -> createVideoSearchTool(profile));
        ensureParameter(videoSearchTool, "page");
        ensureParameter(videoSearchTool, "timeRange");
        ensureParameter(videoSearchTool, "sort");
        NativeTool fetchTool = nativeToolRepo
                .findByProfileSettings_IdAndName(profile.getId(), FETCH_TOOL)
                .orElseGet(() -> createFetchTool(profile));
        removeParameter(fetchTool, "focus");
        removeParameter(fetchTool, "maxCharacters");
        ensureParameter(fetchTool, "responseMode");
        ensureParameter(fetchTool, "format");
        ensureParameter(fetchTool, "timeout");
        nativeToolRepo
                .findByProfileSettings_IdAndName(profile.getId(), "native_browser_fetch")
                .ifPresent(nativeToolRepo::delete);
        NativeTool listTools = nativeToolRepo
                .findByProfileSettings_IdAndName(profile.getId(), LIST_TOOLS_TOOL)
                .orElseGet(() -> createListToolsTool(profile));
        NativeTool loadTools = nativeToolRepo
                .findByProfileSettings_IdAndName(profile.getId(), LOAD_TOOLS_TOOL)
                .orElseGet(() -> createLoadToolsTool(profile));
        return List.of(
                toDto(imageTool),
                toDto(modelsTool),
                toDto(mathTool),
                toDto(appTool),
                toDto(searchTool),
                toDto(imageSearchTool),
                toDto(videoSearchTool),
                toDto(fetchTool),
                toDto(listTools),
                toDto(loadTools),
                ripgrepTool(profile, RipgrepTools.PATHS, RipgrepTools.PATH_DESCRIPTION),
                ripgrepTool(
                        profile,
                        RipgrepTools.NAME,
                        "Search files in registered lab paths. Blocked paths require approval for each search.",
                        "path",
                        "patterns",
                        "options"),
                ripgrepTool(
                        profile, LIST_FILES_TOOL, "List files in registered lab paths.", "path", "recursive", "glob"),
                ripgrepTool(
                        profile,
                        READ_FILE_TOOL,
                        "Read a bounded text file in a registered lab path.",
                        "path",
                        "startLine",
                        "maxLines"),
                ripgrepTool(
                        profile,
                        CommandTools.RUN,
                        "Run a permitted read-only command.",
                        "command",
                        "args",
                        "workingDirectory",
                        "intent",
                        "aiResponseTimeSeconds",
                        "lifetime",
                        "timeoutSeconds"),
                ripgrepTool(
                        profile,
                        CommandTools.STATUS,
                        "Check a command or wait for completion.",
                        "processId",
                        "aiResponseTimeSeconds"),
                ripgrepTool(
                        profile,
                        CommandTools.OUTPUT,
                        "Read a page of command output.",
                        "processId",
                        "stream",
                        "cursor",
                        "maxCharacters"),
                ripgrepTool(profile, CommandTools.CANCEL, "Cancel a running command.", "processId"),
                ripgrepTool(
                        profile,
                        PatchTools.NAME,
                        "Preview text patches or apply with one-time approval.",
                        "workingDirectory",
                        "patch",
                        "dryRun"));
    }

    private NativeToolDto ripgrepTool(ProfileSettings profile, String name, String description, String... parameters) {
        return toDto(nativeToolRepo
                .findByProfileSettings_IdAndName(profile.getId(), name)
                .orElseGet(() -> {
                    NativeTool tool = new NativeTool();
                    tool.setName(name);
                    tool.setDescription(description);
                    tool.setProfileSettings(profile);
                    for (String key : parameters) tool.getParameters().add(parameter(tool, key));
                    return nativeToolRepo.save(tool);
                }));
    }

    @Transactional(readOnly = true)
    public List<NativeToolDto> findAll(Long profileSettingsId) {
        return nativeToolRepo.findAllByProfileSettings_Id(profileSettingsId).stream()
                .map(this::toDto)
                .toList();
    }

    @Transactional
    public NativeToolParameterDto updateParameter(
            Long profileSettingsId, Long toolId, Long parameterId, NativeToolParameterInput input) {
        NativeTool tool = nativeToolRepo
                .findById(toolId)
                .filter(candidate -> candidate.getProfileSettings().getId().equals(profileSettingsId))
                .orElseThrow(
                        () -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Native tool not found: " + toolId));
        NativeToolParameter parameter = tool.getParameters().stream()
                .filter(candidate -> candidate.getId().equals(parameterId))
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Native tool parameter not found: " + parameterId));
        parameter.setValue(
                input == null || input.value() == null ? "" : input.value().trim());
        return new NativeToolParameterDto(parameter.getId(), parameter.getName(), parameter.getValue());
    }

    @Transactional(readOnly = true)
    public String defaultModel(Long profileSettingsId, String toolName) {
        return nativeToolRepo
                .findByProfileSettings_IdAndName(profileSettingsId, toolName)
                .flatMap(tool -> tool.getParameters().stream()
                        .filter(parameter -> "model".equalsIgnoreCase(parameter.getName()))
                        .findFirst())
                .map(NativeToolParameter::getValue)
                .filter(value -> value != null && !value.isBlank())
                .orElseThrow(
                        () -> new IllegalStateException("No default model configured for native tool " + toolName));
    }

    private NativeTool createImageTool(ProfileSettings profile) {
        NativeTool tool = new NativeTool();
        tool.setName(IMAGE_TOOL);
        tool.setDescription("Generate an image for the user and return its resource URL.");
        tool.setProfileSettings(profile);
        tool.getParameters().add(parameter(tool, "prompt"));
        tool.getParameters().add(parameter(tool, "model"));
        return nativeToolRepo.save(tool);
    }

    private NativeTool createModelsTool(ProfileSettings profile) {
        NativeTool tool = new NativeTool();
        tool.setName(IMAGE_MODELS_TOOL);
        tool.setDescription("List image generation models available from the image provider.");
        tool.setProfileSettings(profile);
        return nativeToolRepo.save(tool);
    }

    private NativeTool createMathTool(ProfileSettings profile) {
        NativeTool tool = new NativeTool();
        tool.setName(MATH_TOOL);
        tool.setDescription("Render LaTeX mathematics in an interactive UI app.");
        tool.setProfileSettings(profile);
        tool.getParameters().add(parameter(tool, "latex"));
        return nativeToolRepo.save(tool);
    }

    private NativeTool createMcpAppTool(ProfileSettings profile) {
        NativeTool tool = new NativeTool();
        tool.setName(MCP_APP_TOOL);
        tool.setDescription("Read MCP App metadata stored in the current lab when needed.");
        tool.setProfileSettings(profile);
        tool.getParameters().add(parameter(tool, "fileName"));
        return nativeToolRepo.save(tool);
    }

    private NativeTool createListToolsTool(ProfileSettings profile) {
        NativeTool tool = new NativeTool();
        tool.setName(LIST_TOOLS_TOOL);
        tool.setDescription("List MCP tools available in the current lab.");
        tool.setProfileSettings(profile);
        return nativeToolRepo.save(tool);
    }

    private NativeTool createSearchTool(ProfileSettings profile) {
        NativeTool tool = new NativeTool();
        tool.setName(SEARCH_TOOL);
        tool.setDescription(
                "Find compact web result candidates through OpenSERP with automatic Google, Bing, and DuckDuckGo fallback. Use native_web_fetch to read a selected URL.");
        tool.setProfileSettings(profile);
        tool.getParameters().add(parameter(tool, "query"));
        tool.getParameters().add(parameter(tool, "categories"));
        tool.getParameters().add(parameter(tool, "language"));
        tool.getParameters().add(parameter(tool, "page"));
        tool.getParameters().add(parameter(tool, "limit"));
        tool.getParameters().add(parameter(tool, "timeRange"));
        tool.getParameters().add(parameter(tool, "rss"));
        return nativeToolRepo.save(tool);
    }

    private NativeTool createImageSearchTool(ProfileSettings profile) {
        NativeTool tool = new NativeTool();
        tool.setName(IMAGE_SEARCH_TOOL);
        tool.setDescription("Search for existing images and return image URLs and source metadata.");
        tool.setProfileSettings(profile);
        tool.getParameters().add(parameter(tool, "query"));
        tool.getParameters().add(parameter(tool, "language"));
        tool.getParameters().add(parameter(tool, "limit"));
        return nativeToolRepo.save(tool);
    }

    private NativeTool createVideoSearchTool(ProfileSettings profile) {
        NativeTool tool = new NativeTool();
        tool.setName(VIDEO_SEARCH_TOOL);
        tool.setDescription(
                "Search Google, Bing, and DuckDuckGo for video watch pages and return video metadata in any requested language.");
        tool.setProfileSettings(profile);
        tool.getParameters().add(parameter(tool, "query"));
        tool.getParameters().add(parameter(tool, "language"));
        tool.getParameters().add(parameter(tool, "limit"));
        tool.getParameters().add(parameter(tool, "page"));
        tool.getParameters().add(parameter(tool, "timeRange"));
        tool.getParameters().add(parameter(tool, "sort"));
        return nativeToolRepo.save(tool);
    }

    private NativeTool createLoadToolsTool(ProfileSettings profile) {
        NativeTool tool = new NativeTool();
        tool.setName(LOAD_TOOLS_TOOL);
        tool.setDescription("Load MCP tools for use on the next model step.");
        tool.setProfileSettings(profile);
        tool.getParameters().add(parameter(tool, "toolNames"));
        return nativeToolRepo.save(tool);
    }

    private NativeTool createFetchTool(ProfileSettings profile) {
        NativeTool tool = new NativeTool();
        tool.setName(FETCH_TOOL);
        tool.setDescription("Fetch one public URL and return concise, clean page text for the model.");
        tool.setProfileSettings(profile);
        tool.getParameters().add(parameter(tool, "url"));
        tool.getParameters().add(parameter(tool, "responseMode"));
        tool.getParameters().add(parameter(tool, "format"));
        tool.getParameters().add(parameter(tool, "timeout"));
        return nativeToolRepo.save(tool);
    }

    private NativeToolParameter parameter(NativeTool tool, String name) {
        NativeToolParameter parameter = new NativeToolParameter();
        parameter.setName(name);
        parameter.setValue("");
        parameter.setNativeTool(tool);
        return parameter;
    }

    private void ensureParameter(NativeTool tool, String name) {
        if (tool.getParameters().stream().noneMatch(parameter -> name.equalsIgnoreCase(parameter.getName()))) {
            tool.getParameters().add(parameter(tool, name));
            nativeToolRepo.save(tool);
        }
    }

    private void removeParameter(NativeTool tool, String name) {
        if (tool.getParameters().removeIf(parameter -> name.equalsIgnoreCase(parameter.getName()))) {
            nativeToolRepo.save(tool);
        }
    }

    private NativeToolDto toDto(NativeTool tool) {
        return new NativeToolDto(
                tool.getId(),
                tool.getName(),
                tool.getDescription(),
                tool.getParameters().stream()
                        .map(parameter -> new NativeToolParameterDto(
                                parameter.getId(), parameter.getName(), parameter.getValue()))
                        .toList());
    }
}
