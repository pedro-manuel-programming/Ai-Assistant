package com.example.harnness.Models.Llm;

import com.example.harnness.Models.Llm.Contracts.LlmOptions;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.stereotype.Component;

@Component
public class LlmOptionsMapper {

    public OpenAiChatOptions.Builder toOpenAiChatOptions(LlmOptions options) {
        if (options == null || options.getModel() == null || options.getModel().isBlank()) {
            throw new IllegalArgumentException("Model cannot be null or blank");
        }

        OpenAiChatOptions.Builder builder = OpenAiChatOptions.builder()
                .model(options.getModel())
                .streamUsage(options.getStreamUsage() == null || options.getStreamUsage())
                .parallelToolCalls(options.getParallelToolCalls() == null || options.getParallelToolCalls());

        if (options.getTemperature() != null) {
            builder.temperature(options.getTemperature().doubleValue());
        }
        if (options.getTopP() != null) {
            builder.topP(options.getTopP().doubleValue());
        }
        if (options.getMaxTokens() != null) {
            builder.maxTokens(options.getMaxTokens());
        }
        if (options.getMaxCompletionTokens() != null) {
            builder.maxCompletionTokens(options.getMaxCompletionTokens());
        }
        if (options.getFrequencyPenalty() != null) {
            builder.frequencyPenalty(options.getFrequencyPenalty());
        }
        if (options.getPresencePenalty() != null) {
            builder.presencePenalty(options.getPresencePenalty());
        }
        if (options.getLogitBias() != null) {
            builder.logitBias(options.getLogitBias());
        }
        if (options.getLogprobs() != null) {
            builder.logprobs(options.getLogprobs());
        }
        if (options.getTopLogprobs() != null) {
            builder.topLogprobs(options.getTopLogprobs());
        }
        if (options.getN() != null) {
            builder.n(options.getN());
        }
        if (options.getOutputModalities() != null) {
            builder.outputModalities(options.getOutputModalities());
        }
        if (options.getSeed() != null) {
            builder.seed(options.getSeed());
        }
        if (options.getStop() != null) {
            builder.stop(options.getStop());
        }
        if (options.getUser() != null) {
            builder.user(options.getUser());
        }
        if (options.getParallelToolCalls() != null) {
            builder.parallelToolCalls(options.getParallelToolCalls());
        }
        if (options.getStore() != null) {
            builder.store(options.getStore());
        }
        if (options.getMetadata() != null) {
            builder.metadata(options.getMetadata());
        }
        if (options.getReasoningEffort() != null) {
            builder.reasoningEffort(options.getReasoningEffort());
        }

        return builder;
    }
}
