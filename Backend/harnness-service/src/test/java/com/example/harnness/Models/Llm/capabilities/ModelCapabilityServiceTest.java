package com.example.harnness.Models.Llm.capabilities;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.example.harnness.Models.Llm.Contracts.Llm;
import com.example.harnness.Models.Llm.Contracts.LlmModelDto;
import com.example.harnness.Models.Llm.LlmFactory;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class ModelCapabilityServiceTest {
    private final LlmFactory factory = mock(LlmFactory.class);
    private final ModelCapabilityService service = new ModelCapabilityService(factory);

    @Test
    void validationAndProbesShareMetadataOnlyWithinOneUser() {
        Llm first = catalog(1L, "image");
        Llm second = catalog(2L, "text");

        service.validate("open-ai/example", "model", List.of("image"), 1L);
        var error = assertThrows(
                ResponseStatusException.class,
                () -> service.validate("open-ai/example", "model", List.of("image"), 2L));
        assertEquals(HttpStatus.UNPROCESSABLE_ENTITY, error.getStatusCode());
        assertTrue(service.supportsInput("open-ai/example", "model", "image", 1L));
        assertFalse(service.supportsInput("open-ai/example", "model", "image", 2L));
        verify(first).list("example");
        verify(second).list("example");
    }

    @Test
    void malformedPathsNeverReachTheFactory() {
        String path = "open-ai/example/extra";
        var error = assertThrows(ResponseStatusException.class, () -> service.validateTextOutput(path, "model"));
        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
        assertFalse(service.supportsTools(path, "model"));
        assertFalse(service.supportsInput(path, "model", "image"));
        verifyNoInteractions(factory);
    }

    private Llm catalog(Long userId, String input) {
        Llm client = mock(Llm.class);
        when(factory.create("open-ai", userId)).thenReturn(client);
        when(client.list("example"))
                .thenReturn(List.of(new LlmModelDto(
                        "model",
                        "Model",
                        null,
                        null,
                        Map.of("input_modalities", List.of(input)),
                        List.of(),
                        Map.of())));
        return client;
    }
}
