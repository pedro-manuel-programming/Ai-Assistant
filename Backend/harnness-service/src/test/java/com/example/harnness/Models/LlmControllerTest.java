package com.example.harnness.Models;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.example.harnness.Controller.LlmController;
import com.example.harnness.Models.Llm.LlmService;
import com.example.harnness.Models.Llm.Contracts.LlmResponse;
import com.example.harnness.Models.Llm.Contracts.LlmModelDto;

import reactor.core.publisher.Flux;

@WebMvcTest(LlmController.class)
class LlmControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private LlmService llmService;

    @Test
    void listModelsReturnsAvailableModels() throws Exception {
        when(llmService.listModels("open-ai/open_router"))
                .thenReturn(List.of(
                        new LlmModelDto("openai/gpt-4o-mini", "GPT-4o Mini", null, null, java.util.Map.of(), List.of(), java.util.Map.of()),
                        new LlmModelDto("anthropic/claude-3.5-sonnet", "Claude 3.5 Sonnet", null, null, java.util.Map.of(), List.of(), java.util.Map.of())));

        mockMvc.perform(get("/llm/listModels")
                        .param("path", "open-ai/open_router"))
                .andExpect(status().isOk())
                .andExpect(content().json("[{\"id\":\"openai/gpt-4o-mini\",\"name\":\"GPT-4o Mini\",\"architecture\":{},\"supportedParameters\":[],\"pricing\":{}},{\"id\":\"anthropic/claude-3.5-sonnet\",\"name\":\"Claude 3.5 Sonnet\",\"architecture\":{},\"supportedParameters\":[],\"pricing\":{}}]"));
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
