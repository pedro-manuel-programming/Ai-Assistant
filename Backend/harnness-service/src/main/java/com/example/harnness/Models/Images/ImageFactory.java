package com.example.harnness.Models.Images;

import com.example.harnness.Models.Images.Contracts.ImageGenerator;
import com.example.harnness.Models.Images.Providers.OpenAiImageGenerator;
import com.example.harnness.Models.Llm.credentials.LlmProviderCredentialService;
import lombok.RequiredArgsConstructor;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class ImageFactory {

    private final LlmProviderCredentialService credentialService;
    private final Environment environment;

    public ImageGenerator create(String format) {
        return create(format, null);
    }

    public ImageGenerator create(String format, Long userId) {
        return switch (format) {
            case "open-ai" -> new OpenAiImageGenerator(environment, credentialService, userId);
            default -> throw new IllegalArgumentException("Unsupported image API format: " + format);
        };
    }
}
