package com.example.harnness.Tools.Native;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import com.example.harnness.GlobalSettings.GlobalSettingService.SearchPolicy;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

@Service
@RequiredArgsConstructor
@Slf4j
public class Crawl4aiSearchService {
    private static final Duration TIMEOUT = Duration.ofSeconds(90);
    private static final Semaphore CAPACITY = new Semaphore(2, true);

    private final ObjectMapper objectMapper;

    public String rank(
            String requestId,
            String query,
            String searchResponse,
            int requestedResults,
            SearchPolicy policy) {
        Path directory = null;
        Process process = null;
        boolean acquired = false;
        try {
            acquired = CAPACITY.tryAcquire(2, TimeUnit.SECONDS);
            if (!acquired) throw new IllegalStateException("Crawler capacity is busy");
            directory = Files.createTempDirectory("harnness-crawl4ai-");
            Path input = directory.resolve("search-input.json");
            Path script = directory.resolve("native-search-pipeline.py");
            ObjectNode payload = objectMapper.createObjectNode();
            payload.put("query", query);
            payload.put("requestedResults", requestedResults);
            payload.put("crawlPercent", policy.crawlPercent());
            payload.put("outputPercent", policy.outputPercent());
            payload.put("crawlRetries", policy.crawlRetries());
            payload.set("search", objectMapper.readTree(searchResponse));
            objectMapper.writeValue(input.toFile(), payload);
            try (var source = new ClassPathResource("native-search-pipeline.py").getInputStream()) {
                Files.copy(source, script);
            }

            process = new ProcessBuilder("python3", script.toString(), input.toString()).start();
            Process running = process;
            CompletableFuture<String> stdout = CompletableFuture.supplyAsync(() -> read(running.getInputStream()));
            CompletableFuture<String> stderr = CompletableFuture.supplyAsync(() -> read(running.getErrorStream()));
            if (!process.waitFor(TIMEOUT.toSeconds(), TimeUnit.SECONDS)) {
                destroyTree(process);
                throw new IllegalStateException("Crawl4AI search timed out");
            }
            String output = stdout.get(5, TimeUnit.SECONDS);
            String errors = stderr.get(5, TimeUnit.SECONDS);
            if (process.exitValue() != 0 || output.isBlank()) {
                log.warn("Search {} crawler failed: {}", requestId, abbreviate(errors));
                throw new IllegalStateException("Crawl4AI search failed with exit code " + process.exitValue());
            }
            JsonNode result = objectMapper.readTree(output);
            JsonNode diagnostics = result.get("_diagnostics");
            if (diagnostics != null) log.info("Search {} diagnostics: {}", requestId, diagnostics);
            if (result instanceof ObjectNode objectResult) objectResult.remove("_diagnostics");
            return objectMapper.writeValueAsString(result);
        } catch (IOException | java.util.concurrent.ExecutionException | java.util.concurrent.TimeoutException exception) {
            throw new IllegalStateException("Unable to run Crawl4AI search", exception);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Crawl4AI search was interrupted", exception);
        } finally {
            if (process != null && process.isAlive()) destroyTree(process);
            if (acquired) CAPACITY.release();
            if (directory != null) {
                try (var paths = Files.walk(directory)) {
                    paths
                            .sorted(java.util.Comparator.reverseOrder())
                            .forEach(path -> {
                                try { Files.deleteIfExists(path); } catch (IOException ignored) { }
                            });
                } catch (IOException ignored) {
                }
            }
        }
    }

    private String read(java.io.InputStream stream) {
        try (stream) {
            return new String(stream.readNBytes(1_000_000), StandardCharsets.UTF_8);
        } catch (IOException exception) {
            return exception.getMessage();
        }
    }

    private void destroyTree(Process process) {
        process.toHandle().descendants().forEach(ProcessHandle::destroyForcibly);
        process.destroyForcibly();
    }

    private String abbreviate(String value) {
        if (value == null) return "";
        return value.substring(0, Math.min(value.length(), 1000));
    }
}
