package com.example.harnness.Models.Llm.credentials;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LlmProviderCredentialRepo extends JpaRepository<LlmProviderCredential, Long> {
    Optional<LlmProviderCredential> findByUser_IdAndProviderName(Long userId, String providerName);
}
