package com.example.harnness.Models.Llm.capabilities;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class ProviderPathTest {
    @Test
    void roundTripsFormatAndProvider() {
        ProviderPath path = ProviderPath.parse("open-ai/example");
        assertEquals(new ProviderPath("open-ai", "example"), path);
        assertEquals("open-ai/example", path.toString());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(
            strings = {
                "format",
                "/provider",
                "format/",
                " /provider",
                "format/ ",
                "format/provider/",
                "format/provider/extra",
                "format//provider"
            })
    void rejectsMalformedPaths(String path) {
        var error = assertThrows(ResponseStatusException.class, () -> ProviderPath.parse(path));
        assertEquals(HttpStatus.BAD_REQUEST, error.getStatusCode());
    }
}
