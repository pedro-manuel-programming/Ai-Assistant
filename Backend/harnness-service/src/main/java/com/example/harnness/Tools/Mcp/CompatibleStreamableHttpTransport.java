package com.example.harnness.Tools.Mcp;

import io.modelcontextprotocol.json.TypeRef;
import io.modelcontextprotocol.json.jackson3.JacksonMcpJsonMapper;
import io.modelcontextprotocol.spec.McpClientTransport;
import io.modelcontextprotocol.spec.McpSchema;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import reactor.core.publisher.Mono;

/** Streamable HTTP transport that accepts empty 202 notification responses. */
public final class CompatibleStreamableHttpTransport implements McpClientTransport {
    private final URI endpoint;
    private final HttpClient client;
    private final JacksonMcpJsonMapper mapper = new JacksonMcpJsonMapper(
            tools.jackson.databind.json.JsonMapper.builder().build());
    private final Consumer<HttpRequest.Builder> requestCustomizer;
    private volatile String sessionId;
    private volatile Function<Mono<McpSchema.JSONRPCMessage>, Mono<McpSchema.JSONRPCMessage>> messageHandler;
    private volatile Consumer<Throwable> exceptionHandler = ignored -> {};

    public CompatibleStreamableHttpTransport(String endpoint, Map<String, String> headers) {
        this.endpoint = URI.create(endpoint);
        this.client = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .followRedirects(HttpClient.Redirect.NORMAL)
                .connectTimeout(Duration.ofSeconds(30))
                .build();
        this.requestCustomizer = builder -> headers.forEach(builder::header);
    }

    @Override
    public Mono<Void> connect(Function<Mono<McpSchema.JSONRPCMessage>, Mono<McpSchema.JSONRPCMessage>> handler) {
        this.messageHandler = handler;
        return Mono.empty();
    }

    @Override
    public Mono<Void> sendMessage(McpSchema.JSONRPCMessage message) {
        return Mono.create(sink -> {
            try {
                HttpRequest.Builder builder = HttpRequest.newBuilder(endpoint)
                        .timeout(Duration.ofSeconds(30))
                        .header("Content-Type", "application/json")
                        .header("Accept", "application/json, text/event-stream")
                        .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(message)));
                if (sessionId != null) {
                    builder.header("Mcp-Session-Id", sessionId);
                }
                requestCustomizer.accept(builder);
                client.sendAsync(builder.build(), HttpResponse.BodyHandlers.ofString())
                        .thenAccept(response -> handleResponse(response, sink))
                        .exceptionally(error -> {
                            fail(error, sink);
                            return null;
                        });
            } catch (Exception exception) {
                fail(exception, sink);
            }
        });
    }

    private void handleResponse(HttpResponse<String> response, reactor.core.publisher.MonoSink<Void> sink) {
        response.headers().firstValue("Mcp-Session-Id").ifPresent(value -> sessionId = value);
        if (response.statusCode() == 202
                || response.body() == null
                || response.body().isBlank()) {
            sink.success();
            return;
        }
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            fail(
                    new IllegalStateException(
                            "MCP request failed with HTTP " + response.statusCode() + ": " + response.body()),
                    sink);
            return;
        }
        try {
            String contentType = response.headers().firstValue("Content-Type").orElse("");
            List<String> messages = contentType.toLowerCase().contains("text/event-stream")
                    ? response.body()
                            .lines()
                            .filter(line -> line.startsWith("data:"))
                            .map(line -> line.substring(5).trim())
                            .filter(line -> !line.isBlank())
                            .toList()
                    : List.of(response.body());
            for (String json : messages) {
                McpSchema.JSONRPCMessage inbound = McpSchema.deserializeJsonRpcMessage(mapper, json);
                messageHandler.apply(Mono.just(inbound)).block(Duration.ofSeconds(30));
            }
            sink.success();
        } catch (Exception exception) {
            fail(exception, sink);
        }
    }

    private void fail(Throwable error, reactor.core.publisher.MonoSink<Void> sink) {
        Throwable cause = error.getCause() == null ? error : error.getCause();
        exceptionHandler.accept(cause);
        sink.error(cause);
    }

    @Override
    public Mono<Void> closeGracefully() {
        return Mono.empty();
    }

    @Override
    public <T> T unmarshalFrom(Object value, TypeRef<T> typeRef) {
        return mapper.convertValue(value, typeRef);
    }

    @Override
    public List<String> protocolVersions() {
        return List.of("2025-06-18", "2025-03-26", "2024-11-05");
    }

    @Override
    public void setExceptionHandler(Consumer<Throwable> handler) {
        this.exceptionHandler = handler == null ? ignored -> {} : handler;
    }
}
