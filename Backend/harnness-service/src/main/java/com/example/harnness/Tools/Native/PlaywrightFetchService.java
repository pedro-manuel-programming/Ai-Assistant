package com.example.harnness.Tools.Native;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Service
@Slf4j
public class PlaywrightFetchService {
    private static final int MAX_OUTPUT_BYTES = 4_000_000;

    private final ObjectMapper objectMapper;

    public PlaywrightFetchService(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public BrowserPage fetch(String url, Duration timeout) {
        Path directory = null;
        Process process = null;
        try {
            directory = Files.createTempDirectory("harnness-playwright-fetch-");
            Path script = directory.resolve("native-playwright-fetch.py");
            try (var source = new ClassPathResource("native-playwright-fetch.py").getInputStream()) {
                Files.copy(source, script);
            }

            process = new ProcessBuilder(
                            "python3", script.toString(), url, String.valueOf(Math.max(1, timeout.toSeconds())))
                    .start();
            Process running = process;
            CompletableFuture<String> stdout = CompletableFuture.supplyAsync(() -> read(running.getInputStream()));
            CompletableFuture<String> stderr = CompletableFuture.supplyAsync(() -> read(running.getErrorStream()));

            if (!process.waitFor(timeout.toSeconds() + 5, TimeUnit.SECONDS)) {
                destroyTree(process);
                throw new IllegalStateException("Playwright fetch timed out");
            }
            String output = stdout.get(5, TimeUnit.SECONDS);
            String errors = stderr.get(5, TimeUnit.SECONDS);
            if (process.exitValue() != 0 || output.isBlank()) {
                throw new IllegalStateException(
                        "Playwright fetch failed with exit code " + process.exitValue() + ": " + abbreviate(errors));
            }

            JsonNode result = objectMapper.readTree(output);
            return new BrowserPage(
                    result.path("title").asText(""),
                    result.path("html").asText(""),
                    result.path("text").asText(""),
                    result.path("statusCode").asInt(200),
                    result.path("finalUrl").asText(url));
        } catch (IOException
                | java.util.concurrent.ExecutionException
                | java.util.concurrent.TimeoutException exception) {
            throw new IllegalStateException("Unable to run Playwright fetch", exception);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Playwright fetch was interrupted", exception);
        } finally {
            if (process != null && process.isAlive()) destroyTree(process);
            if (directory != null) deleteTree(directory);
        }
    }

    private String read(java.io.InputStream stream) {
        try (stream) {
            return new String(stream.readNBytes(MAX_OUTPUT_BYTES), StandardCharsets.UTF_8);
        } catch (IOException exception) {
            return exception.getMessage();
        }
    }

    private void destroyTree(Process process) {
        process.toHandle().descendants().forEach(ProcessHandle::destroyForcibly);
        process.destroyForcibly();
    }

    private void deleteTree(Path directory) {
        try (var paths = Files.walk(directory)) {
            paths.sorted(java.util.Comparator.reverseOrder()).forEach(path -> {
                try {
                    Files.deleteIfExists(path);
                } catch (IOException ignored) {
                }
            });
        } catch (IOException ignored) {
        }
    }

    private String abbreviate(String value) {
        if (value == null) return "";
        return value.substring(0, Math.min(value.length(), 1000));
    }

    public record BrowserPage(String title, String html, String text, int statusCode, String finalUrl) {}
}
