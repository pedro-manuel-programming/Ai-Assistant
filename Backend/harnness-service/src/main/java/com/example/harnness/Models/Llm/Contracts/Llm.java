package com.example.harnness.Models.Llm.Contracts;

import java.util.List;

import org.springframework.ai.chat.client.advisor.api.Advisor;
import org.springframework.ai.tool.ToolCallback;

import reactor.core.publisher.Flux;

public interface Llm {

    List<String> list(String provider);

    Flux<LlmResponse> call(String provider,
        String system_prompt,
        String user_prompt,
        LlmOptions options,
        List<Advisor> advisor,
        List<ToolCallback> tools
    );
}
