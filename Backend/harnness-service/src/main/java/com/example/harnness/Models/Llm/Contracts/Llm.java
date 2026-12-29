package com.example.harnness.Models.Llm.Contracts;

import java.util.List;
import org.springframework.ai.chat.client.advisor.api.Advisor;
import org.springframework.ai.content.Media;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.web.multipart.MultipartFile;
import reactor.core.publisher.Flux;

public interface Llm {

    List<LlmModelDto> list(String provider);

    Flux<LlmResponse> call(
            String provider,
            String system_prompt,
            String user_prompt,
            LlmOptions options,
            List<Advisor> advisor,
            List<ToolCallback> tools,
            List<Media> media);

    default Flux<LlmResponse> call(
            String provider,
            String system_prompt,
            String user_prompt,
            LlmOptions options,
            List<Advisor> advisor,
            List<ToolCallback> tools,
            List<Media> media,
            List<MultipartFile> files) {
        return call(provider, system_prompt, user_prompt, options, advisor, tools, media);
    }
}
