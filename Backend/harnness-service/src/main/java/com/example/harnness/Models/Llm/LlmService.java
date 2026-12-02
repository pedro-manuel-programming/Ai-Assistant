package com.example.harnness.Models.Llm;

import java.util.List;

import org.springframework.stereotype.Service;

import com.example.harnness.Models.Llm.Contracts.LlmOptions;
import com.example.harnness.Models.Llm.Contracts.LlmResponse;

import lombok.RequiredArgsConstructor;
import reactor.core.publisher.Flux;

@Service
@RequiredArgsConstructor
public class LlmService {

    private final LlmFactory llmFactory;

    //path = format/provider
    //open-ai/open-router
    public List<String> listModels(String path){
        String[] provider_parts = path.split("/");
        String format = provider_parts[0];
        String provider = provider_parts[1];

        return llmFactory.create(format).list(provider);
    }

    public Flux<LlmResponse> call(
            String path,
            String model,
            String systemPrompt,
            String userPrompt,
            LlmOptions options
        ) {

        String[] providerParts = path.split("/", 2);
        String format = providerParts[0];
        String provider = providerParts[1];

        if(options != null){
            options.setModel(model);
        }else{
            LlmOptions defaultOptions = new LlmOptions();
            defaultOptions.setModel(model);
            options = defaultOptions;
        }

        return llmFactory.create(format)
                .call(provider, systemPrompt, userPrompt, options, null, null);
    }

}
