package com.example.harnness.Models.Llm.credentials;

import com.example.harnness.User.User;
import com.example.harnness.User.UserRepo;
import java.util.Locale;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class LlmProviderCredentialService {
    private static final Set<String> SUPPORTED_PROVIDERS = Set.of("open_router");

    private final LlmProviderCredentialRepo credentialRepo;
    private final UserRepo userRepo;

    @Transactional
    public void save(Long userId, String providerName, String apiKey) {
        String provider = normalizeProvider(providerName);
        if (apiKey == null || apiKey.isBlank()) throw new IllegalArgumentException("API key is required");
        User user = userRepo.findById(userId).orElseThrow(() -> new IllegalArgumentException("User not found"));
        LlmProviderCredential credential =
                credentialRepo.findByUser_IdAndProviderName(userId, provider).orElseGet(LlmProviderCredential::new);
        credential.setUser(user);
        credential.setProviderName(provider);
        credential.setApiKey(apiKey.trim());
        credentialRepo.save(credential);
    }

    public String resolveApiKey(Long userId, String providerName) {
        String provider = normalizeProvider(providerName);
        if (userId == null)
            throw new IllegalStateException("An authenticated user is required for provider: " + provider);
        return credentialRepo
                .findByUser_IdAndProviderName(userId, provider)
                .map(LlmProviderCredential::getApiKey)
                .filter(key -> !key.isBlank())
                .orElseThrow(() -> new IllegalStateException(
                        "No API key configured for provider '" + provider + "'. Add it in Settings > Providers."));
    }

    public boolean isConfigured(Long userId, String providerName) {
        String provider = normalizeProvider(providerName);
        return credentialRepo
                .findByUser_IdAndProviderName(userId, provider)
                .map(LlmProviderCredential::getApiKey)
                .filter(key -> !key.isBlank())
                .isPresent();
    }

    public String normalizeProvider(String value) {
        String provider = value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
        if (!SUPPORTED_PROVIDERS.contains(provider))
            throw new IllegalArgumentException("Unsupported LLM provider: " + value);
        return provider;
    }
}
