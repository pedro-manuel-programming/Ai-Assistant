package com.example.harnness.ProfileSettings.GlobalContext;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface GlobalContextRepo extends JpaRepository<GlobalContext, Long> {

    Optional<GlobalContext> findByProfileSettings_IdAndProfileSettings_User_Id(
            Long profileSettingsId,
            Long userId);

    boolean existsByProfileSettings_IdAndProfileSettings_User_Id(
            Long profileSettingsId,
            Long userId);
}
