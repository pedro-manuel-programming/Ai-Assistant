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
    private Map<String, Object> pricing;
}
