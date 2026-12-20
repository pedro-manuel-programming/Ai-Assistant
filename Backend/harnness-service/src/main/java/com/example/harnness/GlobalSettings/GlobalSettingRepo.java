package com.example.harnness.GlobalSettings;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface GlobalSettingRepo extends JpaRepository<GlobalSetting, Long> {
    Optional<GlobalSetting> findByName(String name);
}
