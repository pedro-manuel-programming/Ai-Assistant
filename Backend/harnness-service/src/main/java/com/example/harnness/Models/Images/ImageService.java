package com.example.harnness.Models.Images;

import com.example.harnness.Models.Images.Contracts.ImageGenerator;
import com.example.harnness.Models.Llm.Contracts.LlmModelDto;
import com.example.harnness.Models.Llm.Contracts.LlmOptions;
import com.example.harnness.Models.Llm.Contracts.LlmResponse;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.content.Media;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;

@Service
@RequiredArgsConstructor
public class ImageService {

    private final ImageFactory imageFactory;

    public Flux<LlmResponse> generate(String path, String prompt, LlmOptions options, List<Media> media) {
        return generate(path, prompt, options, media, null);
    }

    public Flux<LlmResponse> generate(String path, String prompt, LlmOptions options, List<Media> media, Long userId) {
        String[] parts = path.split("/", 2);
        if (parts.length != 2) throw new IllegalArgumentException("Image path must be format/provider");
        ImageGenerator generator = imageFactory.create(parts[0], userId);
        return generator.generate(parts[1], prompt, options, media);
    }

    public List<LlmModelDto> listModels(String path) {
        return listModels(path, null);
    }

    public List<LlmModelDto> listModels(String path, Long userId) {
        String[] parts = path.split("/", 2);
        if (parts.length != 2) throw new IllegalArgumentException("Image path must be format/provider");
        return imageFactory.create(parts[0], userId).listModels(parts[1]).stream()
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
