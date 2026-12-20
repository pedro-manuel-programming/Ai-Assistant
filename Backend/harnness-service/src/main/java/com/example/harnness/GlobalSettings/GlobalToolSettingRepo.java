package com.example.harnness.GlobalSettings;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface GlobalToolSettingRepo extends JpaRepository<GlobalToolSetting, Long> {
    Optional<GlobalToolSetting> findByToolConfig_IdAndName(Long toolConfigId, String name);
    List<GlobalToolSetting> findAllByToolConfig_IdAndType(Long toolConfigId, GlobalToolSettingType type);
}
