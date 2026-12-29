package com.example.harnness.ProfileSettings.SystemPrompt;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface SystemPromptRepo extends JpaRepository<SystemPrompt, Long> {
    Optional<SystemPrompt> findByIdAndProfileSettings_Id(Long id, Long labId);

    List<SystemPrompt> findAllByProfileSettings_IdOrderById(Long labId);

    @Query(
            """
            select p.content from Chat c join c.systemPrompts p
            where c.id = :chatId and c.profileSettings.id = :labId
              and c.profileSettings.user.id = :userId and p.profileSettings = c.profileSettings
              and p.available = true
            order by p.id
            """)
    List<String> findAvailableContent(Long userId, Long labId, Long chatId);
}
