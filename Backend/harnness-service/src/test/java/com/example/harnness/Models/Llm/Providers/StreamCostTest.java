package com.example.harnness.Models.Llm.Providers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

import com.example.harnness.Models.Llm.*;
import com.example.harnness.Models.Llm.Advisor.ToolResultCompactingAdvisor;
import com.example.harnness.Models.Llm.Contracts.LlmOptions;
import com.example.harnness.Models.Llm.Security.Guardrails;
import com.example.harnness.Models.Llm.credentials.LlmProviderCredentialService;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.function.FunctionToolCallback;
import org.springframework.mock.env.MockEnvironment;
import tools.jackson.databind.ObjectMapper;

class StreamCostTest {
    @ParameterizedTest
    @CsvSource({"1,0.0001", "2,0.0003", "3,0.0006"})
    void reportsEachProviderChargeOnce(int steps, double expected) throws Exception {
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        var calls = new AtomicInteger();
        server.createContext("/", exchange -> {
            try (exchange) {
                exchange.getRequestBody().readAllBytes();
                int n = calls.incrementAndGet();
                String delta = n < steps
                        ? """
                        {"role":"assistant","tool_calls":[{"index":0,"id":"call%d","type":"function","function":{"name":"demo","arguments":"{}"}}]}
                        """
                                .formatted(n)
                                .trim()
                        : "{\"role\":\"assistant\",\"content\":\"done\"}";
                String events =
                        """
                        data: {"id":"gen-%1$d","object":"chat.completion.chunk","created":123,"model":"test","choices":[{"index":0,"delta":%2$s,"finish_reason":null}]}

                        data: {"id":"gen-%1$d","object":"chat.completion.chunk","created":123,"model":"test","choices":[{"index":0,"delta":{},"finish_reason":"%3$s"}]}

                        data: {"id":"gen-%1$d","object":"chat.completion.chunk","created":123,"model":"test","choices":[],"usage":{"prompt_tokens":10,"completion_tokens":2,"total_tokens":12,"cost":0.000%1$d}}

                        data: [DONE]

                        """
                                .formatted(n, delta, n < steps ? "tool_calls" : "stop");
                exchange.getResponseHeaders().set("Content-Type", "text/event-stream");
                exchange.sendResponseHeaders(200, 0);
                exchange.getResponseBody().write(events.getBytes(StandardCharsets.UTF_8));
            }
        });
        server.start();
        try {
            var env = new MockEnvironment()
                    .withProperty("test.api_key", "test")
                    .withProperty(
                            "test.base_url",
                            "http://127.0.0.1:" + server.getAddress().getPort());
            ToolCallback tool = FunctionToolCallback.builder("demo", (Void ignored) -> "result")
                    .description("Demo")
                    .inputType(Void.class)
                    .build();
            var tools = List.of(tool);
            var guards = mock(Guardrails.class);
            var credentials = mock(LlmProviderCredentialService.class);
            when(credentials.resolveApiKey(null, "test")).thenReturn("test");
            when(guards.wrapTools(tools, null)).thenReturn(tools);
            var options = new LlmOptions();
            options.setModel("test");
            var advisor = new ToolResultCompactingAdvisor(new DynamicToolSession(tools, tools), new ToolResultStore());
            var result = new OpenAiFormat(env, new LlmOptionsMapper(), guards, credentials, null)
                    .call("test", null, "demo", options, List.of(advisor), tools, List.of(), List.of())
                    .blockLast(Duration.ofSeconds(10));
            assertThat(calls.get()).isEqualTo(steps);
            var json = new ObjectMapper().valueToTree(result);
            assertThat(json.path("cost").asDouble(-1)).as(json.toString()).isEqualTo(expected);
            if (steps > 1)
                assertThat(json.path("native_tokens").path("cost").asDouble(-1)).isEqualTo(expected);
        } finally {
            server.stop(0);
        }
    }
}
