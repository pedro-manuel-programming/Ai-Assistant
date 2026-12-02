package com.example.harnness.Models.Llm.Contracts;

import java.util.List;
import java.util.Map;

import lombok.Getter;
import lombok.Setter;

@Getter 
@Setter
public class LlmOptions {
    private String model;
    private Float temperature;
    private Float topP;
    private Integer maxTokens;
    private Integer maxCompletionTokens;
    private Double frequencyPenalty;
    private Double presencePenalty;
    private Map<String, Integer> logitBias;
    private Boolean logprobs;
    private Integer topLogprobs;
    private Integer n;
    private List<String> outputModalities;
    private Integer seed;
    private List<String> stop;
    private String user;
    private Boolean streamUsage;
    private Boolean parallelToolCalls;
    private Boolean store;
    private Map<String, String> metadata;
    private String reasoningEffort;
}
