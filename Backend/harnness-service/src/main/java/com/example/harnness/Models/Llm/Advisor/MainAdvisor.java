package com.example.harnness.Models.Llm.Advisor;

import com.example.harnness.Models.Llm.Security.Guardrails;
import com.example.harnness.Models.Llm.context.PromptService;
import com.openai.models.completions.CompletionUsage;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.api.StreamAdvisor;
import org.springframework.ai.chat.client.advisor.api.StreamAdvisorChain;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.model.ChatResponse;
import reactor.core.publisher.Flux;

public class MainAdvisor implements StreamAdvisor {

    private final Guardrails guardrails;
    private final PromptService.SystemPrompt configuredSystemPrompt;
    private final List<BigDecimal> charges = new ArrayList<>();

    public BigDecimal reportedCost() {
        if (charges.isEmpty() || charges.contains(null)) return null;
        return charges.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public MainAdvisor(Guardrails guardrails) {
        this(guardrails, null);
    }

    public MainAdvisor(Guardrails guardrails, String systemPrompt) {
        this.guardrails = guardrails;
        this.configuredSystemPrompt = systemPrompt == null ? null : PromptService.splitSystemPrompt(systemPrompt);
    }

    @Override
    public String getName() {
        return "MainAdvisor";
    }

    @Override
    public int getOrder() {
        return 0;
    }

    @Override
    public Flux<ChatClientResponse> adviseStream(ChatClientRequest request, StreamAdvisorChain chain) {

        String systemPrompt = request.prompt().getInstructions().stream()
                .filter(message -> message instanceof SystemMessage)
                .map(Message::getText)
                .findFirst()
                .orElse(null);

        PromptService.SystemPrompt parsedSystemPrompt =
                systemPrompt == null ? configuredSystemPrompt : PromptService.splitSystemPrompt(systemPrompt);

        // The outer tool advisor merges token counts but drops native usage.
        // A provider may repeat the same usage snapshot within one iteration.
        int step = charges.size();
        charges.add(null);
        return chain.nextStream(request).doOnNext(response -> {
            ChatResponse chatResponse = response.chatResponse();
            var usage = chatResponse == null || chatResponse.getMetadata() == null
                    ? null
                    : chatResponse.getMetadata().getUsage();
            if (usage != null && usage.getNativeUsage() instanceof CompletionUsage nativeUsage) {
                var cost = nativeUsage._additionalProperties().get("cost");
                if (cost != null)
                    cost.asNumber().ifPresent(value -> charges.set(step, new BigDecimal(value.toString())));
            }
            if (chatResponse == null || !chatResponse.hasToolCalls()) {
                return;
            }
            guardrails.preExecutionInstructions(chatResponse, parsedSystemPrompt);
        });
    }
}
