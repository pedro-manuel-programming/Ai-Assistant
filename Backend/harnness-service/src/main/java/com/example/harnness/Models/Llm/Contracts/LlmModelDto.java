package com.example.harnness.Models.Llm.Contracts;

import java.util.List;
import java.util.Map;
import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class LlmModelDto {
    private String id;
    private String name;
    private Long created;
    private Long contextLength;
    private Map<String, Object> architecture;
    private List<String> supportedParameters;
    private List<String> reasoningEfforts;
    private Map<String, Object> pricing;
    private String provider;

    public LlmModelDto(
            String id,
            String name,
            Long created,
            Long contextLength,
            Map<String, Object> architecture,
            List<String> supportedParameters,
            Map<String, Object> pricing) {
        this(id, name, created, contextLength, architecture, supportedParameters, pricing, List.of(), null);
    }

    public LlmModelDto(
            String id,
            String name,
            Long created,
            Long contextLength,
            Map<String, Object> architecture,
            List<String> supportedParameters,
            Map<String, Object> pricing,
            List<String> reasoningEfforts,
            String provider) {
        this.id = id;
        this.name = name;
        this.created = created;
        this.contextLength = contextLength;
        this.architecture = architecture;
        this.supportedParameters = supportedParameters;
        this.reasoningEfforts = reasoningEfforts;
        this.pricing = pricing;
        this.provider = provider;
    }

    public LlmModelDto withProvider(String provider) {
        return new LlmModelDto(id, name, created, contextLength, architecture, supportedParameters, pricing, reasoningEfforts, provider);
    }
}
