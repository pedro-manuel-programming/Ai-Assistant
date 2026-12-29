package com.example.harnness.ProfileSettings.LabPath;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LabPathRepo extends JpaRepository<LabPath, Long> {
    List<LabPath> findAllByProfileSettings_IdAndProfileSettings_User_IdOrderByPath(Long labId, Long userId);

    Optional<LabPath> findByIdAndProfileSettings_IdAndProfileSettings_User_Id(Long id, Long labId, Long userId);
}
