package com.example.harnness.ProfileSettings.GlobalContext;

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

@ExtendWith(MockitoExtension.class)
class GlobalContextServiceTest {

    @Mock
    private GlobalContextRepo globalContextRepo;

    @Mock
    private ProfileSettingsRepo profileSettingsRepo;

    @InjectMocks
    private GlobalContextService globalContextService;

    @Test
    void createAssociatesContextWithProfileSettings() {
        ProfileSettings profileSettings = new ProfileSettings();
        GlobalContext context = context();
        when(profileSettingsRepo.findByIdAndUser_Id(2L, 1L))
                .thenReturn(Optional.of(profileSettings));
        when(globalContextRepo.existsByProfileSettings_IdAndProfileSettings_User_Id(2L, 1L))
                .thenReturn(false);
        when(globalContextRepo.save(context)).thenReturn(context);

        globalContextService.create(1L, 2L, context);

        verify(globalContextRepo).save(context);
    }

    @Test
    void updateChangesContextContent() {
        GlobalContext existing = context();
        GlobalContext input = context();
        input.setContent("Updated content");
        when(globalContextRepo.findByProfileSettings_IdAndProfileSettings_User_Id(2L, 1L))
                .thenReturn(Optional.of(existing));
        when(globalContextRepo.save(existing)).thenReturn(existing);

        globalContextService.update(1L, 2L, input);

        verify(globalContextRepo).save(existing);
    }

    private GlobalContext context() {
        GlobalContext context = new GlobalContext();
        context.setName("Default context");
        context.setContent("Assistant context");
        return context;
    }
}
