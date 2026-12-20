package com.example.harnness.Tools.Native;

import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

import javax.xml.parsers.DocumentBuilderFactory;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

import com.example.harnness.GlobalSettings.GlobalSettingService;
import com.example.harnness.GlobalSettings.GlobalSettingService.SearchPolicy;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

@Service
@RequiredArgsConstructor
@Slf4j
public class SearxngSearchService {
    private static final int MIN_RESULTS = 20;
    private static final int MAX_RESULTS = 100;
    private static final int MAX_SEARCH_PAGES = 5;

    private final ObjectMapper objectMapper;
    private final SearxngProcessManager processManager;
    private final Crawl4aiSearchService crawl4aiSearchService;
    private final GlobalSettingService globalSettingService;
    private final RestClient restClient = createRestClient();
    private final Map<String, Set<String>> engineCatalog = new ConcurrentHashMap<>();
    private final Map<String, CachedSearch> searchCache = new ConcurrentHashMap<>();
    private final Map<String, CompletableFuture<String>> inFlightSearches = new ConcurrentHashMap<>();
    private final Map<String, SeenSearchResults> seenSearchResults = new ConcurrentHashMap<>();
    private static final Duration SEARCH_CACHE_TTL = Duration.ofMinutes(5);
    private static final Duration SEEN_RESULTS_TTL = Duration.ofMinutes(15);

    @Value("${harnness.searxng.url:}")
    private String baseUrl;

    public String search(SearchRequest request) {
        return search(request, null);
    }

    public String search(SearchRequest request, String modelCallId) {
        if (modelCallId == null || modelCallId.isBlank()) return executeSearch(request);
        String key = modelCallId.trim() + "\u0000" + cacheKey(request);
        CachedSearch cached = searchCache.get(key);
        if (cached != null && cached.expiresAt().isAfter(java.time.Instant.now())) {
            log.info("Reusing cached search for model call {}", modelCallId);
            return onlyNewResults(modelCallId, cached.response());
        }
        CompletableFuture<String> future = inFlightSearches.computeIfAbsent(key,
                ignored -> CompletableFuture.supplyAsync(() -> executeSearch(request)));
        try {
            String response = future.join();
            searchCache.put(key, new CachedSearch(response, java.time.Instant.now().plus(SEARCH_CACHE_TTL)));
            return onlyNewResults(modelCallId, response);
        } finally {
            inFlightSearches.remove(key, future);
        }
    }

    private String executeSearch(SearchRequest request) {
        if (request == null || request.query() == null || request.query().isBlank()) {
            throw new IllegalArgumentException("A search query is required");
        }
        if (baseUrl == null || baseUrl.isBlank()) {
            throw new IllegalStateException("SearXNG is not configured. Set SEARXNG_URL.");
        }

        SearchPolicy policy = globalSettingService.searchPolicy();
        int requestedResults = Math.max(MIN_RESULTS, Math.min(
                request.limit() == null ? MIN_RESULTS : request.limit(), MAX_RESULTS));
        int page = request.page() == null || request.page() < 1 ? 1 : request.page();
        String requestId = UUID.randomUUID().toString().substring(0, 8);
        ArrayNode combinedResults = objectMapper.createArrayNode();
        Set<String> pageUrls = new HashSet<>();

        log.info("Search {} ensuring persistent SearXNG is ready", requestId);
        processManager.start();
        loadEngineCatalog();
        String engines = selectedEngines(request);
        for (int pageOffset = 0; pageOffset < MAX_SEARCH_PAGES; pageOffset++) {
            int currentPage = page + pageOffset;
            URI searchUri = buildSearchUri(request, requestedResults, currentPage, engines);
            log.info("Search {} requesting SearXNG {} results page {}", requestId,
                    Boolean.TRUE.equals(request.rss()) ? "RSS" : "JSON", currentPage);
            JsonNode response = Boolean.TRUE.equals(request.rss())
                    ? rssToJson(restClient.get().uri(searchUri).retrieve().body(String.class))
                    : restClient.get().uri(searchUri).retrieve().body(JsonNode.class);
            if (response == null) throw new IllegalStateException("SearXNG returned an empty response");
            updateEngineHealth(response);
            int rawCount = response.path("results").size();
            if (response.path("results").isArray()) {
                response.path("results").forEach(result -> {
                    String normalizedUrl = normalizedResultUrl(result.path("url").asText(""));
                    if (!normalizedUrl.isBlank() && pageUrls.add(normalizedUrl)) combinedResults.add(result);
                });
            }
            log.info("Search {} received {} SearXNG results on page {}; accumulated {} unique candidates",
                    requestId, rawCount, currentPage, combinedResults.size());
            String ranked = rankResults(requestId, request, combinedResults, requestedResults, policy);
            if (countValidResults(ranked) >= requestedResults) return ranked;
        }
        return rankResults(requestId, request, combinedResults, requestedResults, policy);
    }

    private URI buildSearchUri(SearchRequest request, int requestedResults, int page, String engines) {
        UriComponentsBuilder uri = UriComponentsBuilder.fromUriString(baseUrl.trim())
                .path("/search")
                .queryParam("q", request.query().trim())
                .queryParam("format", Boolean.TRUE.equals(request.rss()) ? "rss" : "json")
                .queryParam("number_of_results", requestedResults)
                .queryParam("pageno", page);
        if (request.categories() != null && !request.categories().isBlank()) uri.queryParam("categories", request.categories().trim());
        if (request.language() != null && !request.language().isBlank()) uri.queryParam("language", request.language().trim());
        String timeRange = request.timeRange();
        if ((timeRange == null || timeRange.isBlank()) && request.categories() != null
                && request.categories().toLowerCase().contains("news")) timeRange = "day";
        if (timeRange != null && !timeRange.isBlank()
                && java.util.Set.of("day", "week", "month", "year").contains(timeRange.toLowerCase())) {
            uri.queryParam("time_range", timeRange.toLowerCase());
        }
        if (request.safeSearch() != null && request.safeSearch() >= 0 && request.safeSearch() <= 2) {
            uri.queryParam("safesearch", request.safeSearch());
        }
        if (!engines.isBlank()) uri.queryParam("engines", engines);
        return URI.create(uri.build().encode().toUriString());
    }

    private String rankResults(String requestId, SearchRequest request, ArrayNode results,
            int requestedResults, SearchPolicy policy) {
        try {
            ObjectNode payload = objectMapper.createObjectNode();
            payload.put("query", request.query().trim());
            payload.set("results", results);
            String serialized = objectMapper.writeValueAsString(payload);
            log.info("Search {} improving {} accumulated candidates with Crawl4AI and BM25",
                    requestId, results.size());
            return crawl4aiSearchService.rank(requestId, request.query().trim(), serialized,
                    requestedResults, new SearchPolicy(policy.maxResults(), policy.crawlPercent(), 100, policy.crawlRetries()));
        } catch (RuntimeException exception) {
            log.warn("Search {} ranking failed; returning accumulated SearXNG results", requestId, exception);
            try {
                ObjectNode payload = objectMapper.createObjectNode();
                payload.put("query", request.query().trim());
                payload.set("results", results);
                return objectMapper.writeValueAsString(payload);
            } catch (JacksonException serializationException) {
                throw new IllegalStateException("Unable to serialize SearXNG results", serializationException);
            }
        }
    }

    private int countValidResults(String response) {
        try {
            JsonNode results = objectMapper.readTree(response).path("results");
            int valid = 0;
            if (results.isArray()) {
                for (JsonNode result : results) {
                    if (!result.path("url").asText("").isBlank() && !result.path("content").asText("").isBlank()) valid++;
                }
            }
            return valid;
        } catch (JacksonException ignored) {
            return 0;
        }
    }

    private String cacheKey(SearchRequest request) {
        if (request == null) return "null";
        return String.join("\u0000",
                String.valueOf(request.query()), String.valueOf(request.categories()),
                String.valueOf(request.language()), String.valueOf(request.page()),
                String.valueOf(request.limit()), String.valueOf(request.timeRange()),
                String.valueOf(request.engines()), String.valueOf(request.safeSearch()), String.valueOf(request.rss()));
    }

    private synchronized String onlyNewResults(String modelCallId, String response) {
        Instant now = Instant.now();
        seenSearchResults.entrySet().removeIf(entry -> !entry.getValue().expiresAt().isAfter(now));
        SeenSearchResults state = seenSearchResults.computeIfAbsent(modelCallId,
                ignored -> new SeenSearchResults(new LinkedHashSet<>(), now.plus(SEEN_RESULTS_TTL)));
        try {
            JsonNode parsed = objectMapper.readTree(response);
            if (!(parsed instanceof ObjectNode object) || !object.path("results").isArray()) return response;
            ArrayNode filtered = objectMapper.createArrayNode();
            int originalCount = object.path("results").size();
            for (JsonNode result : object.path("results")) {
                String url = normalizedResultUrl(result.path("url").asText(""));
                if (url.isBlank() || state.urls().add(url)) filtered.add(result);
            }
            object.set("results", filtered);
            ObjectNode deduplication = objectMapper.createObjectNode();
            deduplication.put("received", originalCount);
            deduplication.put("new", filtered.size());
            deduplication.put("duplicatesRemoved", originalCount - filtered.size());
            object.set("deduplication", deduplication);
            return objectMapper.writeValueAsString(object);
        } catch (JacksonException exception) {
            log.warn("Unable to deduplicate search results for model call {}", modelCallId, exception);
            return response;
        }
    }

    private String normalizedResultUrl(String value) {
        try {
            URI uri = URI.create(value.trim());
            if (uri.getScheme() == null || uri.getHost() == null) return "";
            return new URI(uri.getScheme().toLowerCase(), uri.getUserInfo(), uri.getHost().toLowerCase(),
                    uri.getPort(), uri.getPath(), uri.getQuery(), null).toString();
        } catch (Exception ignored) {
            return "";
        }
    }

    private JsonNode rssToJson(String xml) {
        if (xml == null || xml.isBlank()) throw new IllegalStateException("SearXNG returned an empty RSS response");
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            factory.setXIncludeAware(false);
            factory.setExpandEntityReferences(false);
            Element channel = (Element) factory.newDocumentBuilder()
                    .parse(new java.io.ByteArrayInputStream(xml.getBytes(java.nio.charset.StandardCharsets.UTF_8)))
                    .getElementsByTagName("channel").item(0);
            ObjectNode response = objectMapper.createObjectNode();
            ArrayNode results = objectMapper.createArrayNode();
            NodeList items = channel == null ? null : channel.getElementsByTagName("item");
            if (items != null) {
                for (int index = 0; index < items.getLength(); index++) {
                    Element item = (Element) items.item(index);
                    ObjectNode result = objectMapper.createObjectNode();
                    result.put("title", rssText(item, "title"));
                    result.put("url", rssText(item, "link"));
                    result.put("content", rssText(item, "description"));
                    result.put("publishedDate", rssText(item, "pubDate"));
                    results.add(result);
                }
            }
            response.set("results", results);
            return response;
        } catch (Exception exception) {
            throw new IllegalStateException("Unable to parse SearXNG RSS response", exception);
        }
    }

    private String rssText(Element parent, String tagName) {
        NodeList nodes = parent.getElementsByTagName(tagName);
        return nodes.getLength() == 0 ? "" : nodes.item(0).getTextContent().trim();
    }

    private static RestClient createRestClient() {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(5));
        requestFactory.setReadTimeout(Duration.ofSeconds(20));
        return RestClient.builder().requestFactory(requestFactory).build();
    }

    private void updateEngineHealth(JsonNode response) {
        Set<String> successful = new HashSet<>();
        Map<String, String> failed = new java.util.HashMap<>();
        JsonNode results = response.get("results");
        if (results != null && results.isArray()) {
            results.forEach(result -> {
                String engine = result.path("engine").asText("").trim();
                if (!engine.isBlank()) successful.add(engine);
                JsonNode engines = result.get("engines");
                if (engines != null && engines.isArray()) {
                    engines.forEach(item -> {
                        String name = item.asText("").trim();
                        if (!name.isBlank()) successful.add(name);
                    });
                }
            });
        }

        JsonNode unavailable = response.get("unresponsive_engines");
        if (unavailable != null && unavailable.isArray()) {
            unavailable.forEach(item -> {
                String engine = item.isArray() && item.size() > 0 ? item.get(0).asText("").trim() : item.asText("").trim();
                String reason = item.isArray() && item.size() > 1 ? item.get(1).asText("unavailable") : "unavailable";
                if (!engine.isBlank()) failed.put(engine, reason);
            });
        }
        globalSettingService.recordEngineResults(successful, failed);
    }

    private void loadEngineCatalog() {
        if (!engineCatalog.isEmpty()) return;
        synchronized (engineCatalog) {
            if (!engineCatalog.isEmpty()) return;
            try {
                JsonNode config = restClient.get()
                        .uri(URI.create(baseUrl.trim() + "/config"))
                        .retrieve()
                        .body(JsonNode.class);
                if (config == null || !config.path("engines").isArray()) return;
                config.path("engines").forEach(engine -> {
                    if (!engine.path("enabled").asBoolean(false)) return;
                    String name = engine.path("name").asText("").trim();
                    Set<String> categories = new HashSet<>();
                    engine.path("categories").forEach(category -> categories.add(category.asText("general")));
                    if (!name.isBlank()) engineCatalog.put(name, categories);
                });
                log.info("Loaded {} enabled SearXNG engines into the search catalog", engineCatalog.size());
            } catch (RuntimeException exception) {
                log.warn("Unable to load the SearXNG engine catalog; using default engine selection");
            }
        }
    }

    private String selectedEngines(SearchRequest request) {
        Set<String> disabled = globalSettingService.disabledEngines();
        if (request.engines() != null && !request.engines().isBlank()) {
            return java.util.Arrays.stream(request.engines().split(","))
                    .map(String::trim)
                    .filter(engine -> !engine.isBlank() && !disabled.contains(engine))
                    .collect(java.util.stream.Collectors.joining(","));
        }
        if (disabled.isEmpty() || engineCatalog.isEmpty()) return "";
        Set<String> categories = request.categories() == null || request.categories().isBlank()
                ? Set.of("general")
                : java.util.Arrays.stream(request.categories().split(","))
                        .map(String::trim)
                        .collect(java.util.stream.Collectors.toSet());
        return engineCatalog.entrySet().stream()
                .filter(entry -> !disabled.contains(entry.getKey()))
                .filter(entry -> entry.getValue().stream().anyMatch(categories::contains))
                .map(Map.Entry::getKey)
                .sorted()
                .collect(java.util.stream.Collectors.joining(","));
    }

    public record SearchRequest(
            String query,
            String categories,
            String language,
            Integer page,
            Integer limit,
            String timeRange,
            String engines,
            Integer safeSearch,
            Boolean rss) {
    }

    private record CachedSearch(String response, java.time.Instant expiresAt) {
    }

    private record SeenSearchResults(Set<String> urls, Instant expiresAt) {
    }
}
