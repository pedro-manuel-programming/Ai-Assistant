package com.example.harnness.Tools.Native;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import com.example.harnness.Files.FileStorageService;
import com.example.harnness.Models.Images.ImageFactory;
import com.example.harnness.Models.Images.ImageService;
import com.sun.net.httpserver.HttpServer;
import tools.jackson.databind.ObjectMapper;

class NativeImageToolsTest {
    private HttpServer server;
    private LlmExtender tools;

    @BeforeEach
    void setUp() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.start();
        var env = new MockEnvironment()
                .withProperty("open_router.base_url", "http://127.0.0.1:" + server.getAddress().getPort() + "/v1")
                .withProperty("open_router.api_key", "test");
        var settings = mock(NativeToolService.class);
        when(settings.defaultModel(2L, "native_generate_image")).thenReturn("test/image");
        tools = new LlmExtender(new ImageService(new ImageFactory(env)), mock(FileStorageService.class),
                new ObjectMapper(), settings, mock(SearxngSearchService.class), mock(WebFetchService.class));
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    private void respond(String path, String json) {
        server.createContext(path, exchange -> {
            try (exchange) {
                byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type", "application/json");
                exchange.sendResponseHeaders(200, bytes.length);
                exchange.getResponseBody().write(bytes);
            }
        });
    }

    @Test
    void listsImageModels() {
        respond("/v1/models", """
                {"data":[{"id":"test/image","architecture":{"output_modalities":["image"]}},{"id":"test/text"}]}
                """);
        assertThat(tools.imageModelsTool().call("{}")).contains("test/image").doesNotContain("test/text");
    }

    @Test
    void exposesConciseWebFetchToolDefinition() {
        assertThat(tools.webFetchTool().getToolDefinition().name()).isEqualTo("native_web_fetch");
        assertThat(tools.webFetchTool().getToolDefinition().description())
                .contains("exact public HTTP(S) page")
                .contains("format")
                .contains("timeout");
    }

    @Test
    void returnsGeneratedImageUrl() {
        respond("/v1/images", """
                {"data":[{"url":"https://example.org/circle.png"}]}
                """);
        assertThat(tools.imageGenerationTool(1L, 2L).call("""
                {"model":"default","prompt":"A blue circle"}
                """)).contains("https://example.org/circle.png");
    }
}
