package com.example.harnness.ProfileSettings;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ProfileSettingsRepo extends JpaRepository<ProfileSettings, Long> {

    List<ProfileSettings> findAllByUser_Id(Long userId);

    Optional<ProfileSettings> findByIdAndUser_Id(Long id, Long userId);

    Optional<ProfileSettings> findByNameIgnoreCase(String name);

    Optional<ProfileSettings> findByUser_IdAndNameIgnoreCase(Long userId, String name);
}
