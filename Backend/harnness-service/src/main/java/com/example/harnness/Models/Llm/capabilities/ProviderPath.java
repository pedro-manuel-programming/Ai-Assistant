package com.example.harnness.Models.Llm.capabilities;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** Routes a request to an API format and provider, independently of the model ID. */
public record ProviderPath(String format, String provider) {

    /** Requires exactly two nonblank segments, including no trailing slash. */
    public static ProviderPath parse(String path) {
        String[] parts = path == null ? new String[0] : path.split("/", -1);
        if (parts.length != 2 || parts[0].isBlank() || parts[1].isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid LLM provider path: " + path);
        }
        return new ProviderPath(parts[0], parts[1]);
    }

    @Override
    public String toString() {
        return format + "/" + provider;
    }
}
