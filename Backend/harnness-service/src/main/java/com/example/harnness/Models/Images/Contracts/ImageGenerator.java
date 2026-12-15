package com.example.harnness.Models.Images.Contracts;

import java.util.List;

import org.springframework.ai.content.Media;

import com.example.harnness.Models.Llm.Contracts.LlmOptions;
import com.example.harnness.Models.Llm.Contracts.LlmResponse;
import com.example.harnness.Models.Llm.Contracts.LlmModelDto;

import reactor.core.publisher.Flux;

public interface ImageGenerator {
    Flux<LlmResponse> generate(String provider, String prompt, LlmOptions options, List<Media> media);
    List<LlmModelDto> listModels(String provider);
}
