package com.example.harnness.Tools.Native;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import com.example.harnness.ProfileSettings.ProfileSettings;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class NativeToolService {

    private static final String IMAGE_TOOL = "native_generate_image";
    private static final String IMAGE_MODELS_TOOL = "native_list_image_models";
    private static final String MATH_TOOL = "native_render_math";
    private static final String MCP_APP_TOOL = "native_read_mcp_app";

    private final NativeToolRepo nativeToolRepo;

    @Transactional
    public List<NativeToolDto> ensureDefaults(ProfileSettings profile) {
        NativeTool imageTool = nativeToolRepo.findByProfileSettings_IdAndName(profile.getId(), IMAGE_TOOL)
                .orElseGet(() -> createImageTool(profile));
        NativeTool modelsTool = nativeToolRepo.findByProfileSettings_IdAndName(profile.getId(), IMAGE_MODELS_TOOL)
                .orElseGet(() -> createModelsTool(profile));
        NativeTool mathTool = nativeToolRepo.findByProfileSettings_IdAndName(profile.getId(), MATH_TOOL)
                .orElseGet(() -> createMathTool(profile));
        NativeTool appTool = nativeToolRepo.findByProfileSettings_IdAndName(profile.getId(), MCP_APP_TOOL)
                .orElseGet(() -> createMcpAppTool(profile));
        return List.of(toDto(imageTool), toDto(modelsTool), toDto(mathTool), toDto(appTool));
    }

    @Transactional(readOnly = true)
    public List<NativeToolDto> findAll(Long profileSettingsId) {
        return nativeToolRepo.findAllByProfileSettings_Id(profileSettingsId).stream()
                .map(this::toDto)
                .toList();
    }

    @Transactional
    public NativeToolParameterDto updateParameter(
            Long profileSettingsId,
            Long toolId,
            Long parameterId,
            NativeToolParameterInput input) {
        NativeTool tool = nativeToolRepo.findById(toolId)
                .filter(candidate -> candidate.getProfileSettings().getId().equals(profileSettingsId))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Native tool not found: " + toolId));
        NativeToolParameter parameter = tool.getParameters().stream()
                .filter(candidate -> candidate.getId().equals(parameterId))
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Native tool parameter not found: " + parameterId));
        parameter.setValue(input == null || input.value() == null ? "" : input.value().trim());
        return new NativeToolParameterDto(parameter.getId(), parameter.getName(), parameter.getValue());
    }

    @Transactional(readOnly = true)
    public String defaultModel(Long profileSettingsId, String toolName) {
        return nativeToolRepo.findByProfileSettings_IdAndName(profileSettingsId, toolName)
                .flatMap(tool -> tool.getParameters().stream()
                        .filter(parameter -> "model".equalsIgnoreCase(parameter.getName()))
                        .findFirst())
                .map(NativeToolParameter::getValue)
                .filter(value -> value != null && !value.isBlank())
                .orElseThrow(() -> new IllegalStateException(
                        "No default model configured for native tool " + toolName));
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

    private NativeToolParameter parameter(NativeTool tool, String name) {
        NativeToolParameter parameter = new NativeToolParameter();
        parameter.setName(name);
        parameter.setValue("");
        parameter.setNativeTool(tool);
        return parameter;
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
