package com.example.harnness.Tools.Native;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.sun.net.httpserver.HttpServer;
import com.example.harnness.GlobalSettings.GlobalSettingService;
import com.example.harnness.GlobalSettings.GlobalSettingService.SearchPolicy;

import tools.jackson.databind.ObjectMapper;

class SearxngSearchServiceTest {
    private HttpServer server;
    private SearxngSearchService service;
    private AtomicInteger searchRequests;

    @BeforeEach
    void setUp() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        searchRequests = new AtomicInteger();
        server.createContext("/search", exchange -> {
            try (exchange) {
                searchRequests.incrementAndGet();
                byte[] response = "{\"results\":[{\"title\":\"Example\",\"url\":\"https://example.com/article\"}]}"
                        .getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type", "application/json");
                exchange.sendResponseHeaders(200, response.length);
                exchange.getResponseBody().write(response);
            }
        });
        server.start();
        SearxngProcessManager processManager = mock(SearxngProcessManager.class);
        Crawl4aiSearchService crawl4aiSearchService = mock(Crawl4aiSearchService.class);
        GlobalSettingService globalSettingService = mock(GlobalSettingService.class);
        when(globalSettingService.searchPolicy()).thenReturn(new SearchPolicy(50, 70, 90, 1));
        when(globalSettingService.disabledEngines()).thenReturn(java.util.Set.of());
        when(crawl4aiSearchService.rank(
                anyString(), anyString(), anyString(), org.mockito.ArgumentMatchers.anyInt(),
                org.mockito.ArgumentMatchers.any(SearchPolicy.class)))
                .thenAnswer(invocation -> invocation.getArgument(2));
        service = new SearxngSearchService(
                new ObjectMapper(), processManager, crawl4aiSearchService, globalSettingService);
        ReflectionTestUtils.setField(service, "baseUrl",
                "http://127.0.0.1:" + server.getAddress().getPort());
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    @Test
    void queriesConfiguredSearxngJsonEndpoint() {
        String response = service.search(new SearxngSearchService.SearchRequest(
                "spring ai", "general", "en", 2, 10, null, null, 1, false));

        assertThat(response).contains("Example");
    }

    @Test
    void reusesIdenticalSearchesWithinOneModelCall() {
        SearxngSearchService.SearchRequest request = new SearxngSearchService.SearchRequest(
                "spring ai", "general", "en", 1, 10, null, null, 1, false);

        service.search(request, "model-call-1");
        service.search(request, "model-call-1");

        assertThat(searchRequests).hasValue(5);
    }

    @Test
    void removesResultsAlreadyReturnedEarlierInTheSameModelCall() {
        SearxngSearchService.SearchRequest first = new SearxngSearchService.SearchRequest(
                "spring ai", "general", "en", 1, 10, null, null, 1, false);
        SearxngSearchService.SearchRequest second = new SearxngSearchService.SearchRequest(
                "spring framework", "general", "en", 1, 10, null, null, 1, false);

        String firstResponse = service.search(first, "model-call-2");
        String secondResponse = service.search(second, "model-call-2");

        assertThat(firstResponse).contains("\"new\":1");
        assertThat(secondResponse).contains("\"new\":0").contains("\"duplicatesRemoved\":1");
    }
}
