package com.example.harnness.Models.Llm;

import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;

import com.example.harnness.Models.Llm.Contracts.Llm;
import com.example.harnness.Models.Llm.Providers.OpenAiFormat;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Getter
public class LlmFactory {

    private  final Environment environment;
    private final LlmOptionsMapper llmOptionsMapper;

    public Llm create(String api_format){
        switch (api_format) {
            case "open-ai":
                return new OpenAiFormat(environment, llmOptionsMapper);
        
            default:
                return null;
        }
    }
}
