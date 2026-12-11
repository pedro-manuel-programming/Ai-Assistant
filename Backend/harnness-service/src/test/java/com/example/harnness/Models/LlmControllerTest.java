package com.example.harnness.Models;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;

import com.example.harnness.Models.Llm.LlmController;
import com.example.harnness.Models.Llm.LlmService;
import com.example.harnness.Models.Llm.Contracts.LlmResponse;

import reactor.core.publisher.Flux;

@WebMvcTest(LlmController.class)
class LlmControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private LlmService llmService;

    @Test
    void listModelsReturnsAvailableModels() throws Exception {
        when(llmService.listModels("open-ai/open_router"))
                .thenReturn(List.of("openai/gpt-4o-mini", "anthropic/claude-3.5-sonnet"));

        mockMvc.perform(get("/llm/listModels")
                        .param("path", "open-ai/open_router"))
                .andExpect(status().isOk())
                .andExpect(content().json("[\"openai/gpt-4o-mini\",\"anthropic/claude-3.5-sonnet\"]"));
    }

    @Test
    void callStreamsModelResponse() throws Exception {
        when(llmService.call(
                "open-ai/open_router",
                "openai/gpt-4o-mini",
                "You are helpful.",
                "Hello",
                null
        ))
                .thenReturn(Flux.just(
                        LlmResponse.builder()
                                .metadata(false)
                                .text("Hello")
                                .build(),
                        LlmResponse.builder()
                                .metadata(false)
                                .text(" from the model")
                                .build()));

        mockMvc.perform(get("/llm/call")
                        .param("path", "open-ai/open_router")
                        .param("model", "openai/gpt-4o-mini")
                        .param("systemPrompt", "You are helpful.")
                        .param("userPrompt", "Hello"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_EVENT_STREAM));
    }

    @Test
    void userCallStreamsModelResponseForUser() throws Exception {
        when(llmService.userCall(
                "alice",
                "open-ai/open_router",
                "openai/gpt-4o-mini",
                "You are helpful.",
                "Hello",
                null,
                null,
                null,
                null
        ))
                .thenReturn(Flux.just(
                        LlmResponse.builder()
                                .metadata(false)
                                .text("Hello")
                                .build()));

        mockMvc.perform(get("/llm/userCall")
                        .param("user", "alice")
                        .param("path", "open-ai/open_router")
                        .param("model", "openai/gpt-4o-mini")
                        .param("systemPrompt", "You are helpful.")
                        .param("userPrompt", "Hello"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_EVENT_STREAM));
    }
}
