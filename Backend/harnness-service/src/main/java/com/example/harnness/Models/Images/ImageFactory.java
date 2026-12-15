package com.example.harnness.Models.Images;

import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;

import com.example.harnness.Models.Images.Contracts.ImageGenerator;
import com.example.harnness.Models.Images.Providers.OpenAiImageGenerator;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ImageFactory {

    private final Environment environment;

    public ImageGenerator create(String format) {
        return switch (format) {
            case "open-ai" -> new OpenAiImageGenerator(environment);
            default -> throw new IllegalArgumentException("Unsupported image API format: " + format);
        };
    }
}
