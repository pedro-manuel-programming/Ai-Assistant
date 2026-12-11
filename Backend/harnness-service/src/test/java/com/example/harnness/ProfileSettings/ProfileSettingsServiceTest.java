package com.example.harnness.ProfileSettings;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.example.harnness.User.User;
import com.example.harnness.User.UserRepo;

@ExtendWith(MockitoExtension.class)
class ProfileSettingsServiceTest {

    @Mock
    private ProfileSettingsRepo profileSettingsRepo;

    @Mock
    private UserRepo userRepo;

    @InjectMocks
    private ProfileSettingsService profileSettingsService;

    @Test
    void createAssociatesProfileSettingsWithUser() {
        User user = new User();
        ProfileSettings settings = settings("Default", "Default profile");
        when(userRepo.findById(1L)).thenReturn(Optional.of(user));
        when(profileSettingsRepo.save(settings)).thenReturn(settings);

        profileSettingsService.create(1L, settings);

        verify(profileSettingsRepo).save(settings);
    }

    @Test
    void deleteRemovesOnlyTheUserProfileSettings() {
        ProfileSettings settings = settings("Default", "Default profile");
        when(profileSettingsRepo.findByIdAndUser_Id(10L, 1L))
                .thenReturn(Optional.of(settings));

        profileSettingsService.delete(1L, 10L);

        verify(profileSettingsRepo).delete(settings);
    }

    private ProfileSettings settings(String name, String description) {
        ProfileSettings settings = new ProfileSettings();
        settings.setName(name);
        settings.setDescription(description);
        return settings;
    }
}
