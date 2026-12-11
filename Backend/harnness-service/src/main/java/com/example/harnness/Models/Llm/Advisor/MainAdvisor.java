package com.example.harnness.Models.Llm.Advisor;

import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.api.StreamAdvisor;
import org.springframework.ai.chat.client.advisor.api.StreamAdvisorChain;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;

import com.example.harnness.Models.Llm.LlmService;
import com.example.harnness.Models.Llm.Security.Guardrails;

import lombok.RequiredArgsConstructor;
import reactor.core.publisher.Flux;

@RequiredArgsConstructor
public class MainAdvisor implements StreamAdvisor{

    private final Guardrails guardrails;

    @Override
    public String getName() {
        return "MainAdvisor";
    }

    @Override
    public int getOrder() {
        return 0;
    }

    @Override
    public Flux<ChatClientResponse> adviseStream(ChatClientRequest request,
            StreamAdvisorChain chain) {

        String systemPrompt = request.prompt().getInstructions().stream()
                .filter(message -> message instanceof SystemMessage)
                .map(Message::getText)
                .findFirst()
                .orElse(null);

        LlmService.SystemPrompt parsedSystemPrompt = systemPrompt == null
                ? null
                : LlmService.splitSystemPrompt(systemPrompt);

        return chain.nextStream(request).
        doOnNext(response -> {
                ChatResponse chatResponse = response.chatResponse();
                if (chatResponse == null || !chatResponse.hasToolCalls()) {return;}
                guardrails.preExecutionInstructions(chatResponse, parsedSystemPrompt);
            });
    }

}
