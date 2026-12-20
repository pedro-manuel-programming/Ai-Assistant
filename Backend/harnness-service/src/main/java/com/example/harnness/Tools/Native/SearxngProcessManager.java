package com.example.harnness.Tools.Native;

import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.file.Path;
import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;

import jakarta.annotation.PreDestroy;

import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
public class SearxngProcessManager {
    private static final Duration STARTUP_TIMEOUT = Duration.ofSeconds(90);
    private static final Duration POLL_INTERVAL = Duration.ofMillis(250);

    private final String command;
    private final Path settingsPath;
    private final URI healthUri;
    private Process process;

    public SearxngProcessManager(
            @Value("${harnness.searxng.command:python3}") String command,
            @Value("${harnness.searxng.settings-path:./searxng/settings.yml}") String settingsPath,
            @Value("${harnness.searxng.url:http://127.0.0.1:8082}") String baseUrl) {
        this.command = command;
        this.settingsPath = Path.of(settingsPath);
        this.healthUri = URI.create(baseUrl + "/");
    }

    public synchronized void start() {
        if (process != null && process.isAlive()) return;
        try {
            ProcessBuilder builder = new ProcessBuilder(command, "-m", "searx.webapp")
                    .redirectErrorStream(true)
                    .redirectOutput(ProcessBuilder.Redirect.INHERIT);
            builder.environment().put("SEARXNG_SETTINGS_PATH", settingsPath.toAbsolutePath().toString());
            try {
                process = builder.start();
            } catch (IOException exception) {
                throw new IllegalStateException("Unable to start SearXNG", exception);
            }
            waitUntilReady();
            log.info("SearXNG search process started");
        } catch (RuntimeException exception) {
            stop();
            throw exception;
        }
    }

    @EventListener(ApplicationReadyEvent.class)
    public void startWithApplication() {
        try {
            start();
        } catch (RuntimeException exception) {
            log.error("SearXNG failed to start with the application; searches will retry lazily", exception);
        }
    }

    public synchronized void stop() {
        if (process == null) return;
        process.destroy();
        try {
            if (!process.waitFor(5, java.util.concurrent.TimeUnit.SECONDS)) process.destroyForcibly();
        } catch (InterruptedException exception) {
            process.destroyForcibly();
            Thread.currentThread().interrupt();
        } finally {
            process = null;
            log.info("SearXNG search process stopped");
        }
    }

    @PreDestroy
    public void shutdown() {
        stop();
    }

    private void waitUntilReady() {
        long deadline = System.nanoTime() + STARTUP_TIMEOUT.toNanos();
        while (System.nanoTime() < deadline) {
            if (process == null || !process.isAlive()) {
                throw new IllegalStateException("SearXNG exited during startup");
            }
            try {
                HttpURLConnection connection = (HttpURLConnection) healthUri.toURL().openConnection();
                connection.setConnectTimeout(500);
                connection.setReadTimeout(500);
                connection.setRequestMethod("GET");
                if (connection.getResponseCode() < 500) return;
                connection.disconnect();
            } catch (IOException ignored) {
                // SearXNG is still binding its port.
            }
            try {
                Thread.sleep(POLL_INTERVAL.toMillis());
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Interrupted while starting SearXNG", exception);
            }
        }
        throw new IllegalStateException("SearXNG did not become ready within " + STARTUP_TIMEOUT);
    }
}
