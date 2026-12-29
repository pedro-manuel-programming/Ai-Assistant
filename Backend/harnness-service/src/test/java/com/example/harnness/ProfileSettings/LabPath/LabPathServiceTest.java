package com.example.harnness.ProfileSettings.LabPath;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.example.harnness.ProfileSettings.ProfileSettings;
import com.example.harnness.ProfileSettings.ProfileSettingsRepo;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class LabPathServiceTest {
    private final LabPathRepo paths = mock(LabPathRepo.class);
    private final ProfileSettingsRepo labs = mock(ProfileSettingsRepo.class);
    private final LabPathService service = new LabPathService(paths, labs);

    @Test
    void createsPathOwnedByLabAndDefaultsToBlocked() {
        var lab = new ProfileSettings();
        when(labs.findByIdAndUser_Id(2L, 1L)).thenReturn(Optional.of(lab));
        when(paths.save(any(LabPath.class))).thenAnswer(call -> call.getArgument(0));

        var input = new LabPath();
        input.setPath("/Users/demo/Documents");
        var saved = service.create(1L, 2L, input);

        assertThat(saved.getProfileSettings()).isSameAs(lab);
        assertThat(saved.getPermission()).isEqualTo(PathPermission.BLOCKED);
    }

    @Test
    void updatesPermissionOnlyForOwnedPath() {
        var path = new LabPath();
        path.setPath("/workspace");
        path.setPermission(PathPermission.BLOCKED);
        when(paths.findByIdAndProfileSettings_IdAndProfileSettings_User_Id(4L, 2L, 1L))
                .thenReturn(Optional.of(path));
        when(paths.save(any(LabPath.class))).thenAnswer(call -> call.getArgument(0));

        var input = new LabPath();
        input.setPath("/workspace");
        input.setPermission(PathPermission.ALLOWED);
        var updated = service.update(1L, 2L, 4L, input);

        assertThat(updated.getPermission()).isEqualTo(PathPermission.ALLOWED);
    }

    @Test
    void rejectsPathFromAnotherUserLab() {
        when(labs.findByIdAndUser_Id(2L, 1L)).thenReturn(Optional.empty());

        var error = assertThrows(ResponseStatusException.class, () -> service.findAll(1L, 2L));

        assertThat(error.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }
}
