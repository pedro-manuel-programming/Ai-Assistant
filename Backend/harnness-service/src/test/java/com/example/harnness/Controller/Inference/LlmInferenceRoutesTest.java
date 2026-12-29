package com.example.harnness.Controller.Inference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.harnness.Models.Llm.Contracts.InferenceRequest;
import com.example.harnness.Models.Llm.Contracts.LlmOptions;
import com.example.harnness.Models.Llm.LlmService;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.format.support.DefaultFormattingConversionService;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import reactor.core.publisher.Flux;

class LlmInferenceRoutesTest {
    private final LlmService service = mock(LlmService.class);
    private final Authentication principal = new UsernamePasswordAuthenticationToken("42", null, List.of());
    private final LlmOptions options = new LlmOptions();
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.getContext().setAuthentication(principal);
        when(service.userCall(eq(42L), any(InferenceRequest.class))).thenReturn(Flux.empty());
        // Isolate controller forwarding from the application's options conversion format.
        var conversion = new DefaultFormattingConversionService();
        conversion.addConverter(String.class, LlmOptions.class, value -> options);
        mvc = MockMvcBuilders.standaloneSetup(new LlmController(service))
                .setConversionService(conversion)
                .build();
    }

    @AfterEach
    void clearIdentity() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void getUsesPrincipalAndPreservesUnspecifiedPruning() throws Exception {
        mvc.perform(get("/llm/userCall")
                        .principal(principal)
                        .param("user", "999")
                        .param("path", "provider")
                        .param("model", "model-a")
                        .param("systemPrompt", "system")
                        .param("userPrompt", "hello")
                        .param("options", "configured")
                        .param("outputModalities", "text", "image")
                        .param("profile", "work")
                        .param("chatId", "7")
                        .param("filters", "a", "b")
                        .param("inputMediaUrls", "media/1", "media/2")
                        .header("X-Model-Call-Id", "  call-1  "))
                .andExpect(status().isOk());

        var request = capturedRequest();
        assertThat(request.providerPath()).isEqualTo("provider");
        assertThat(request.model()).isEqualTo("model-a");
        assertThat(request.systemPrompt()).isEqualTo("system");
        assertThat(request.userPrompt()).isEqualTo("hello");
        assertThat(request.options()).isSameAs(options);
        assertThat(options.getOutputModalities()).containsExactly("text", "image");
        assertThat(request.profile()).isEqualTo("work");
        assertThat(request.chatId()).isEqualTo(7L);
        assertThat(request.filters()).containsExactlyInAnyOrder("a", "b");
        assertThat(request.inputMediaUrls()).containsExactly("media/1", "media/2");
        assertThat(request.files()).isEmpty();
        assertThat(request.modelCallId()).isEqualTo("call-1");
        assertThat(request.pruneContext()).isNull();
        assertThat(request.pruneTools()).isNull();
        assertThat(request.pruneSkills()).isNull();
    }

    @Test
    void multipartUsesPrincipalAndForwardsFilesAndExplicitPruning() throws Exception {
        var file = new MockMultipartFile("files", "note.txt", "text/plain", new byte[] {1});
        mvc.perform(multipart("/llm/userCall")
                        .file(file)
                        .principal(principal)
                        .param("user", "999")
                        .param("path", "provider")
                        .param("model", "model-a")
                        .param("userPrompt", "hello")
                        .param("outputModalities", "text")
                        .param("pruneContext", "false")
                        .param("pruneTools", "true")
                        .param("pruneSkills", "false")
                        .header("X-Model-Call-Id", "   "))
                .andExpect(status().isOk());

        var request = capturedRequest();
        assertThat(request.files()).containsExactly(file);
        assertThat(request.options().getOutputModalities()).containsExactly("text");
        assertThat(request.pruneContext()).isFalse();
        assertThat(request.pruneTools()).isTrue();
        assertThat(request.pruneSkills()).isFalse();
        assertThat(request.modelCallId())
                .isEqualTo(UUID.fromString(request.modelCallId()).toString());
    }

    @Test
    void multipartAllowsMissingFilesAndOptions() throws Exception {
        mvc.perform(multipart("/llm/userCall")
                        .principal(principal)
                        .param("path", "provider")
                        .param("model", "model-a")
                        .param("userPrompt", "hello"))
                .andExpect(status().isOk());

        var request = capturedRequest();
        assertThat(request.files()).isEmpty();
        assertThat(request.filters()).isEmpty();
        assertThat(request.inputMediaUrls()).isEmpty();
        assertThat(request.options()).isNull();
        assertThat(request.pruneContext()).isNull();
        assertThat(request.pruneTools()).isNull();
        assertThat(request.pruneSkills()).isNull();
        assertThat(request.modelCallId())
                .isEqualTo(UUID.fromString(request.modelCallId()).toString());
    }

    @Test
    void callPassesAuthenticatedId() throws Exception {
        when(service.call("provider", "model-a", null, "hello", null, 42L)).thenReturn(Flux.empty());
        mvc.perform(get("/llm/call")
                        .principal(principal)
                        .param("path", "provider")
                        .param("model", "model-a")
                        .param("userPrompt", "hello"))
                .andExpect(status().isOk());
        verify(service).call("provider", "model-a", null, "hello", null, 42L);
    }

    @Test
    void listModelsPassesAuthenticatedId() throws Exception {
        mvc.perform(get("/llm/listModels").principal(principal).param("path", "provider"))
                .andExpect(status().isOk());
        verify(service).listModels("provider", 42L);
    }

    private InferenceRequest capturedRequest() {
        var captor = ArgumentCaptor.forClass(InferenceRequest.class);
        verify(service).userCall(eq(42L), captor.capture());
        return captor.getValue();
    }
}
