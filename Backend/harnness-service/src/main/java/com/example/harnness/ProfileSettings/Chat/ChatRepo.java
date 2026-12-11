package com.example.harnness.ProfileSettings.Chat;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ChatRepo extends JpaRepository<Chat, Long> {

    List<Chat> findAllByProfileSettings_IdAndProfileSettings_User_Id(
            Long profileSettingsId,
            Long userId);

    Optional<Chat> findByIdAndProfileSettings_IdAndProfileSettings_User_Id(
            Long id,
            Long profileSettingsId,
            Long userId);
}
