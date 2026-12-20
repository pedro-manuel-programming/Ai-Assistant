package com.example.harnness.GlobalSettings;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface GlobalToolConfigRepo extends JpaRepository<GlobalToolConfig, Long> {
    Optional<GlobalToolConfig> findByGlobalSetting_NameAndName(String globalSettingName, String name);
}
