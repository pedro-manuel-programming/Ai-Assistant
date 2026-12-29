package com.example.harnness.ProfileSettings.LabPath;

import com.example.harnness.ProfileSettings.ProfileSettings;
import com.example.harnness.ProfileSettings.ProfileSettingsRepo;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class LabPathService {
    private final LabPathRepo pathRepo;
    private final ProfileSettingsRepo profileSettingsRepo;

    @Transactional
    public LabPath create(Long userId, Long labId, LabPath input) {
        ProfileSettings lab = findLab(userId, labId);
        input.setId(null);
        input.setProfileSettings(lab);
        if (input.getPermission() == null) input.setPermission(PathPermission.BLOCKED);
        if (input.getAllowSubfolders() == null) input.setAllowSubfolders(true);
        return pathRepo.save(input);
    }

    @Transactional(readOnly = true)
    public List<LabPath> findAll(Long userId, Long labId) {
        findLab(userId, labId);
        return pathRepo.findAllByProfileSettings_IdAndProfileSettings_User_IdOrderByPath(labId, userId);
    }

    @Transactional
    public LabPath update(Long userId, Long labId, Long id, LabPath input) {
        LabPath existing = findOwned(userId, labId, id);
        existing.setPath(input.getPath());
        existing.setPermission(input.getPermission() == null ? PathPermission.BLOCKED : input.getPermission());
        existing.setAllowSubfolders(input.getAllowSubfolders() == null || input.getAllowSubfolders());
        return pathRepo.save(existing);
    }

    @Transactional
    public void delete(Long userId, Long labId, Long id) {
        pathRepo.delete(findOwned(userId, labId, id));
    }

    private LabPath findOwned(Long userId, Long labId, Long id) {
        return pathRepo.findByIdAndProfileSettings_IdAndProfileSettings_User_Id(id, labId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Lab path not found: " + id));
    }

    private ProfileSettings findLab(Long userId, Long labId) {
        return profileSettingsRepo
                .findByIdAndUser_Id(labId, userId)
                .orElseThrow(() ->
                        new ResponseStatusException(HttpStatus.NOT_FOUND, "Profile settings not found: " + labId));
    }
}
