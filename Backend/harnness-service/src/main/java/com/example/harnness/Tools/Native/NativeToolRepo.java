package com.example.harnness.Tools.Native;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface NativeToolRepo extends JpaRepository<NativeTool, Long> {
    List<NativeTool> findAllByProfileSettings_Id(Long profileSettingsId);
    Optional<NativeTool> findByProfileSettings_IdAndName(Long profileSettingsId, String name);
}
