package com.example.harnness.Models.Images;

import java.util.List;

import org.springframework.ai.content.Media;
import org.springframework.stereotype.Service;

import com.example.harnness.Models.Images.Contracts.ImageGenerator;
import com.example.harnness.Models.Llm.Contracts.LlmOptions;
import com.example.harnness.Models.Llm.Contracts.LlmResponse;
import com.example.harnness.Models.Llm.Contracts.LlmModelDto;

import lombok.RequiredArgsConstructor;
import reactor.core.publisher.Flux;

@Service
@RequiredArgsConstructor
public class ImageService {

    private final ImageFactory imageFactory;

    public Flux<LlmResponse> generate(String path, String prompt, LlmOptions options, List<Media> media) {
        String[] parts = path.split("/", 2);
        if (parts.length != 2) throw new IllegalArgumentException("Image path must be format/provider");
        ImageGenerator generator = imageFactory.create(parts[0]);
        return generator.generate(parts[1], prompt, options, media);
    }

    public List<LlmModelDto> listModels(String path) {
        String[] parts = path.split("/", 2);
        if (parts.length != 2) throw new IllegalArgumentException("Image path must be format/provider");
        return imageFactory.create(parts[0]).listModels(parts[1]).stream()
                .filter(model -> {
                    Object architecture = model.getArchitecture();
                    return architecture instanceof java.util.Map<?, ?> values
                            && values.get("output_modalities") instanceof Iterable<?> modalities
                            && java.util.stream.StreamSupport.stream(modalities.spliterator(), false)
                                    .anyMatch(value -> "image".equalsIgnoreCase(String.valueOf(value)));
                })
                .toList();
    }
}
