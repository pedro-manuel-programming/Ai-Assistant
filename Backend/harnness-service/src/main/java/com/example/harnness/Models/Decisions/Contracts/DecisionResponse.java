package com.example.harnness.Models.Decisions.Contracts;

import java.util.Map;

import com.fasterxml.jackson.annotation.JsonProperty;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class DecisionResponse {
    private String id;
    private String model;
    private String provider;
    private Map<String, DecisionAnswer> answers;
    private DecisionUsage usage;

    @Getter
    @Setter
    @NoArgsConstructor
    public static class DecisionAnswer {
        private String type;
        private Double noul;
        private String choice;
        private Double score;
        private Map<String, Object> box;
        private Map<String, Double> probabilities;
        private Double confidence;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    public static class DecisionUsage {
        @JsonProperty("input_tokens")
        private Integer inputTokens;
        @JsonProperty("output_tokens")
        private Integer outputTokens;
        private Double cost;
    }
}
