package com.example.harnness.Controller;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.harnness.Tools.Native.NativeToolDto;
import com.example.harnness.ProfileSettings.ProfileSettingsService;
import com.example.harnness.Tools.Native.NativeToolService;
import com.example.harnness.Tools.Native.NativeToolParameterDto;
import com.example.harnness.Tools.Native.NativeToolParameterInput;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/users/{userId}/profile-settings/{profileSettingsId}/native-tools")
@RequiredArgsConstructor
public class NativeToolsController {

    private final ProfileSettingsService profileSettingsService;
    private final NativeToolService nativeToolService;

    @GetMapping
    public List<NativeToolDto> findAll(
            @PathVariable Long userId,
            @PathVariable Long profileSettingsId) {
        nativeToolService.ensureDefaults(profileSettingsService.findById(userId, profileSettingsId));
        return nativeToolService.findAll(profileSettingsId);
    }

    @PutMapping("/{toolId}/parameters/{parameterId}")
    public NativeToolParameterDto updateParameter(
            @PathVariable Long userId,
            @PathVariable Long profileSettingsId,
            @PathVariable Long toolId,
            @PathVariable Long parameterId,
            @RequestBody NativeToolParameterInput input) {
        profileSettingsService.findById(userId, profileSettingsId);
        return nativeToolService.updateParameter(profileSettingsId, toolId, parameterId, input);
    }
}
