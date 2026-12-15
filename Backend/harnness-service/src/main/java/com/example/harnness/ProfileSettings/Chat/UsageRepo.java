package com.example.harnness.ProfileSettings.Chat;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface UsageRepo extends JpaRepository<Usage, Long> {
    Optional<Usage> findByChat_Id(Long chatId);
}
