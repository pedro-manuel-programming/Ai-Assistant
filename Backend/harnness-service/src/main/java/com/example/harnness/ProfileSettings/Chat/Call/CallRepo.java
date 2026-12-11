package com.example.harnness.ProfileSettings.Chat.Call;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface CallRepo extends JpaRepository<Call, Long> {

    List<Call> findAllByChat_IdAndChat_ProfileSettings_IdAndChat_ProfileSettings_User_Id(
            Long chatId,
            Long profileSettingsId,
            Long userId);

    List<Call> findAllByChat_IdOrderByCreatedDateAsc(Long chatId);

    Optional<Call> findByIdAndChat_IdAndChat_ProfileSettings_IdAndChat_ProfileSettings_User_Id(
            Long id,
            Long chatId,
            Long profileSettingsId,
            Long userId);
}
