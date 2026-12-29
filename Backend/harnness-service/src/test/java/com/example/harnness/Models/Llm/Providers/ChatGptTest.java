package com.example.harnness.Models.Llm.Providers;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.example.harnness.Models.Llm.Contracts.LlmOptions;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.util.UriComponentsBuilder;
import tools.jackson.databind.ObjectMapper;

class ChatGptTest {
    @Test
    void loginRefreshStreamAndLogout(@TempDir Path directory) throws Exception {
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        var body = new AtomicReference<String>();
        var bearer = new AtomicReference<String>();
        var catalogRequests = new AtomicInteger();
        var stream = new AtomicReference<>(
                "data: {\"type\":\"response.output_text.delta\",\"delta\":\"Hello\",\"sequence_number\":1,\"item_id\":\"item\",\"output_index\":0,\"content_index\":0}\n\n"
                        + "data: {\"type\":\"response.completed\",\"sequence_number\":2,\"response\":{\"id\":\"resp_test\",\"object\":\"response\",\"created_at\":1,\"status\":\"completed\",\"model\":\"demo\",\"output\":[],\"usage\":{\"input_tokens\":7,\"output_tokens\":2,\"total_tokens\":9}}}\n\n");
        server.createContext("/", exchange -> {
            try (exchange) {
                String path = exchange.getRequestURI().getPath();
                if (path.startsWith("/models")) catalogRequests.incrementAndGet();
                body.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
                bearer.set(exchange.getRequestHeaders().getFirst("Authorization"));
                String result =
                        switch (path) {
                            case "/api/accounts/oauth/token" -> body.get().contains("grant_type=refresh_token")
                                    ? """
                            {"access_token":"fresh","refresh_token":"rotated","expires_in":3600}
                            """
                                    : """
                            {"id_token":"id","access_token":"initial","refresh_token":"first","expires_in":10,
                             "scope":"resource.invoke chatgpt.tokens.use.direct offline_access"}
                            """;
                            case "/models" -> """
                            {"models":[
                              {"slug":"demo","visibility":"list","supported_reasoning_levels":[{"effort":"high"},{"effort":"custom"}]},
                              {"slug":"other-model","visibility":"list","capabilities":{"reasoning":{"supported_efforts":["broker-low","broker-high"]}}},
                              {"slug":"other","visibility":"hide"}]}
                            """;
                            case "/responses" -> stream.get();
                            default -> "";
                        };
                exchange.getResponseHeaders()
                        .set("Content-Type", path.equals("/responses") ? "text/event-stream" : "application/json");
                exchange.sendResponseHeaders(200, 0);
                exchange.getResponseBody().write(result.getBytes(StandardCharsets.UTF_8));
            }
        });
        server.start();
        try {
            String url = "http://127.0.0.1:" + server.getAddress().getPort();
            var mapper = new ObjectMapper();
            var decoder = mock(JwtDecoder.class);
            var auth = RestClient.create(url);
            var sessions = new ChatGptSessions(mapper, directory, 8081, decoder, auth);
            var query = UriComponentsBuilder.fromUri(sessions.start(1)).build().getQueryParams();
            assertThat(query.getFirst("client_id")).isEqualTo("dynamic_agent_client");
            String state = query.getFirst("state");
            when(decoder.decode("id"))
                    .thenReturn(Jwt.withTokenValue("id")
                            .header("alg", "RS256")
                            .subject("account")
                            .audience(List.of("issued"))
                            .expiresAt(Instant.now().plusSeconds(60))
                            .claim("nonce", query.getFirst("nonce"))
                            .build());
            sessions.complete(state, "code", "issued", null);
            assertThat(body.get()).contains("client_id=issued", "code_verifier=");
            assertThatThrownBy(() -> sessions.complete(state, "code", "issued", null))
                    .isInstanceOf(ResponseStatusException.class);
            var restarted = new ChatGptSessions(mapper, directory, 8081, decoder, auth);
            assertThatThrownBy(() -> restarted.access(2)).isInstanceOf(ResponseStatusException.class);
            assertThat(restarted.access(1)).isEqualTo("fresh");
            assertThat(body.get()).contains("refresh_token=first");
            var provider = new ChatGptFormat(restarted, 1, url);
            var catalog = provider.list("openai");
            assertThat(catalogRequests.get()).isEqualTo(1);
            assertThat(catalog).extracting(m -> m.getId()).containsExactly("demo", "other-model");
            assertThat(catalog.get(0).getReasoningEfforts()).containsExactly("high", "custom");
            assertThat(catalog.get(0).getSupportedParameters()).contains("tools", "tool_choice");
            assertThat(catalog.get(0).getArchitecture().get("input_modalities"))
                    .asList()
                    .contains("image", "file");
            assertThat(catalog.get(1).getReasoningEfforts()).containsExactly("broker-low", "broker-high");
            var options = new LlmOptions();
            options.setModel("demo");
            options.setReasoningEffort("high");
            var responses = provider.call("openai", "rules", "hi", options, null, null, List.of())
                    .collectList()
                    .block(Duration.ofSeconds(5));
            assertThat(bearer.get()).isEqualTo("Bearer fresh");
            assertThat(mapper.readTree(body.get()).path("store").asBoolean()).isFalse();
            assertThat(mapper.readTree(body.get()).at("/reasoning/effort").asString()).isEqualTo("high");
            assertThat(responses).hasSize(2);
            assertThat(responses.get(0).getText()).isEqualTo("Hello");
            assertThat(responses.get(1).getInput_tokens()).isEqualTo(7);
            options.setReasoningEffort(null);
            stream.set(
                    "data: {\"type\":\"response.created\",\"sequence_number\":0,\"response\":{\"id\":\"resp_test\",\"object\":\"response\",\"created_at\":1,\"status\":\"in_progress\",\"model\":\"demo\",\"output\":[]}}\n\n");
            assertThatThrownBy(() -> provider.call("openai", "", "hi", options, null, null, List.of())
                            .blockLast(Duration.ofSeconds(5)))
                    .hasMessageContaining("before completion");
            assertThat(mapper.readTree(body.get()).at("/reasoning/effort").isMissingNode()).isTrue();
            assertThat(restarted.logout(1)).isTrue();
            assertThat(body.get()).contains("token=rotated");
            assertThat(restarted.status(1).connected()).isFalse();
            assertThat(restarted.start(1).toString()).contains("client_id=issued", query.getFirst("ext_agent_host_id"));
        } finally {
            server.stop(0);
        }
    }
}
