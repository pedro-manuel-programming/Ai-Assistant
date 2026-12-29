package com.example.harnness.Tools.Native;

import jakarta.annotation.PreDestroy;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.GZIPInputStream;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;

@Service
@Slf4j
public class SearxngProcessManager {
    private static final Duration STARTUP_TIMEOUT = Duration.ofSeconds(90);
    private static final Duration POLL_INTERVAL = Duration.ofMillis(250);
    private static final String RELEASE_BASE = "https://github.com/karust/openserp/releases/download/v";

    private final String version;
    private final Path binaryPath;
    private final String configuredBrowserPath;
    private final URI healthUri;
    private Process process;

    public SearxngProcessManager(
            @Value("${harnness.openserp.version:0.8.22}") String version,
            @Value("${harnness.openserp.binary-path:./storage/openserp/openserp}") String binaryPath,
            @Value("${harnness.openserp.browser-path:}") String browserPath,
            @Value("${harnness.openserp.url:http://127.0.0.1:7000}") String baseUrl) {
        this.version = version;
        Path configuredPath = Path.of(binaryPath);
        this.binaryPath =
                platform().equals("windows") && !configuredPath.toString().endsWith(".exe")
                        ? Path.of(configuredPath + ".exe")
                        : configuredPath;
        this.configuredBrowserPath = browserPath == null ? "" : browserPath.trim();
        this.healthUri = URI.create(baseUrl + "/health");
    }

    public synchronized void start() {
        if (process != null && process.isAlive()) return;
        try {
            ensureBinary();
            List<String> command = new ArrayList<>(
                    List.of(binaryPath.toAbsolutePath().toString(), "serve", "-a", "127.0.0.1", "-p", port()));
            browserPath().ifPresent(path -> {
                command.add("--browser-path");
                command.add(path.toString());
            });
            ProcessBuilder builder = new ProcessBuilder(command);
            builder.redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.INHERIT);
            process = builder.start();
            waitUntilReady();
            log.info("OpenSERP search process started");
        } catch (RuntimeException | IOException exception) {
            stop();
            throw new IllegalStateException("Unable to start OpenSERP", exception);
        }
    }

    @EventListener(ApplicationReadyEvent.class)
    public void startWithApplication() {
        try {
            start();
        } catch (RuntimeException exception) {
            log.error("OpenSERP failed to start with the application; searches will retry lazily", exception);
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
            log.info("OpenSERP search process stopped");
        }
    }

    @PreDestroy
    public void shutdown() {
        stop();
    }

    private void ensureBinary() throws IOException {
        if (Files.isRegularFile(binaryPath) && Files.isExecutable(binaryPath)) return;
        Files.createDirectories(binaryPath.toAbsolutePath().getParent());
        String platform = platform();
        String asset = "openserp-" + platform + "-" + architecture() + "-" + version + ".tgz";
        URI downloadUri = URI.create(RELEASE_BASE + version + "/" + asset);
        log.info("Downloading OpenSERP {} for {}", version, platform + "/" + architecture());
        HttpResponse<byte[]> response;
        try {
            response = HttpClient.newBuilder()
                    .followRedirects(HttpClient.Redirect.NORMAL)
                    .build()
                    .send(
                            HttpRequest.newBuilder(downloadUri)
                                    .timeout(Duration.ofMinutes(5))
                                    .GET()
                                    .build(),
                            HttpResponse.BodyHandlers.ofByteArray());
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IOException("Interrupted while downloading OpenSERP", exception);
        }
        if (response.statusCode() / 100 != 2) {
            throw new IOException("OpenSERP download failed with HTTP " + response.statusCode() + ": " + downloadUri);
        }
        Path temporary = Files.createTempFile(binaryPath.toAbsolutePath().getParent(), "openserp-", ".tmp");
        try {
            extractBinary(response.body(), temporary, platform.equals("windows"));
            Files.move(
                    temporary,
                    binaryPath.toAbsolutePath(),
                    StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE);
            if (!platform.equals("windows")) binaryPath.toFile().setExecutable(true, false);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    private void extractBinary(byte[] archive, Path target, boolean windows) throws IOException {
        try (InputStream input = new GZIPInputStream(new ByteArrayInputStream(archive))) {
            byte[] header = new byte[512];
            while (readFully(input, header) == 512) {
                if (header[0] == 0) break;
                String name = text(header, 0, 100);
                long size = Long.parseLong(text(header, 124, 12).trim().replace("\0", ""), 8);
                byte[] content = input.readNBytes(Math.toIntExact(size));
                if (name.endsWith(windows ? "openserp.exe" : "openserp")) {
                    Files.write(target, content);
                    return;
                }
                long padding = (512 - (size % 512)) % 512;
                input.skipNBytes(padding);
            }
        }
        throw new IOException("OpenSERP binary was not found in the release archive");
    }

    private int readFully(InputStream input, byte[] buffer) throws IOException {
        int offset = 0;
        while (offset < buffer.length) {
            int read = input.read(buffer, offset, buffer.length - offset);
            if (read < 0) return offset;
            offset += read;
        }
        return offset;
    }

    private String text(byte[] bytes, int offset, int length) {
        int end = offset;
        while (end < offset + length && bytes[end] != 0) end++;
        return new String(bytes, offset, end - offset, StandardCharsets.US_ASCII);
    }

    private String platform() {
        String os = System.getProperty("os.name", "").toLowerCase();
        if (os.contains("win")) return "windows";
        if (os.contains("mac") || os.contains("darwin")) return "darwin";
        return "linux";
    }

    private String architecture() {
        String arch = System.getProperty("os.arch", "").toLowerCase();
        if (arch.contains("aarch64") || arch.contains("arm64")) return "arm64";
        if (arch.contains("86") || arch.contains("amd64") || arch.contains("x86_64")) return "amd64";
        throw new IllegalStateException("Unsupported OpenSERP architecture: " + arch);
    }

    private String port() {
        return healthUri.getPort() < 0 ? "7000" : Integer.toString(healthUri.getPort());
    }

    private java.util.Optional<Path> browserPath() {
        if (!configuredBrowserPath.isBlank()) return executable(Path.of(configuredBrowserPath));
        for (String candidate : List.of(
                "/usr/bin/chromium",
                "/usr/bin/chromium-browser",
                "/usr/bin/google-chrome",
                "/Applications/Google Chrome.app/Contents/MacOS/Google Chrome")) {
            java.util.Optional<Path> path = executable(Path.of(candidate));
            if (path.isPresent()) return path;
        }
        Path playwrightCache = Path.of(System.getProperty("user.home", ""), ".cache", "ms-playwright");
        if (Files.isDirectory(playwrightCache)) {
            try (var paths = Files.walk(playwrightCache)) {
                return paths.filter(path -> path.getFileName().toString().equals("chrome"))
                        .map(this::executable)
                        .filter(java.util.Optional::isPresent)
                        .map(java.util.Optional::get)
                        .findFirst();
            } catch (IOException ignored) {
                // OpenSERP can still use its own browser discovery if none is found.
            }
        }
        return java.util.Optional.empty();
    }

    private java.util.Optional<Path> executable(Path path) {
        return Files.isRegularFile(path) && Files.isExecutable(path)
                ? java.util.Optional.of(path)
                : java.util.Optional.empty();
    }

    private void waitUntilReady() {
        long deadline = System.nanoTime() + STARTUP_TIMEOUT.toNanos();
        while (System.nanoTime() < deadline) {
            if (process == null || !process.isAlive())
                throw new IllegalStateException("OpenSERP exited during startup");
            try {
                HttpURLConnection connection =
                        (HttpURLConnection) healthUri.toURL().openConnection();
                connection.setConnectTimeout(500);
                connection.setReadTimeout(500);
                connection.setRequestMethod("GET");
                if (connection.getResponseCode() < 500) return;
                connection.disconnect();
            } catch (IOException ignored) {
                // OpenSERP is still binding its port.
            }
            try {
                Thread.sleep(POLL_INTERVAL.toMillis());
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Interrupted while starting OpenSERP", exception);
            }
        }
        throw new IllegalStateException("OpenSERP did not become ready within " + STARTUP_TIMEOUT);
    }
}
