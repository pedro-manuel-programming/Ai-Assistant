package com.example.harnness.Models.Llm.Advisor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.api.StreamAdvisorChain;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;

import com.example.harnness.Models.Llm.Security.Guardrails;

import reactor.core.publisher.Flux;

class MainAdvisorTest {

    @Test
    void deniedToolCallStopsTheAdvisorStream() {
        Guardrails guardrails = mock(Guardrails.class);
        MainAdvisor advisor = new MainAdvisor(guardrails);
        ChatClientRequest request = mock(ChatClientRequest.class);
        Prompt prompt = mock(Prompt.class);
        StreamAdvisorChain chain = mock(StreamAdvisorChain.class);
        ChatClientResponse response = mock(ChatClientResponse.class);
        ChatResponse chatResponse = mock(ChatResponse.class);
        RuntimeException denied = new RuntimeException("Tool execution denied");

        when(request.prompt()).thenReturn(prompt);
        when(prompt.getInstructions()).thenReturn(java.util.List.of());
        when(chain.nextStream(request)).thenReturn(Flux.just(response));
        when(response.chatResponse()).thenReturn(chatResponse);
        when(chatResponse.hasToolCalls()).thenReturn(true);
        doThrow(denied).when(guardrails).preExecutionInstructions(chatResponse, null);

        RuntimeException actual = assertThrows(
                RuntimeException.class,
                () -> advisor.adviseStream(request, chain).blockLast());

        assertEquals(denied, actual);
    }
}
