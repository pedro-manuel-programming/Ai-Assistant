package com.example.harnness.ProfileSettings.Mcp;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.example.harnness.ProfileSettings.ProfileSettings;
import com.example.harnness.ProfileSettings.ProfileSettingsRepo;
import com.example.harnness.Tools.Mcp.McpStorage.Mcp;
import com.example.harnness.Tools.Mcp.McpStorage.McpRepo;
import com.example.harnness.Tools.Mcp.McpStorage.McpService;

@ExtendWith(MockitoExtension.class)
class McpServiceTest {

    @Mock
    private McpRepo mcpRepo;

    @Mock
    private ProfileSettingsRepo profileSettingsRepo;

    @InjectMocks
    private McpService mcpService;

    @Test
    void createAssociatesMcpWithProfileSettings() {
        ProfileSettings profileSettings = new ProfileSettings();
        Mcp mcp = new Mcp();
        mcp.setName("filesystem");
        mcp.setType("local");
        when(profileSettingsRepo.findByIdAndUser_Id(2L, 1L))
                .thenReturn(Optional.of(profileSettings));

        mcpService.create(1L, 2L, mcp);

        verify(profileSettingsRepo).save(profileSettings);
    }
}
