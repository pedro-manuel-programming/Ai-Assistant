package com.example.harnness.Tools.Native;

import com.example.harnness.GlobalSettings.GlobalSettingService;
import java.net.URI;
import java.net.URLDecoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.xml.parsers.DocumentBuilderFactory;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.util.UriComponentsBuilder;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

@Service
@RequiredArgsConstructor
@Slf4j
public class SearxngSearchService {
    private static final int MIN_RESULTS = 5;
    private static final int MAX_RESULTS = 50;
    private static final int MAX_SEARCH_PAGES = 5;
    private static final Duration OPEN_SERP_READ_TIMEOUT = Duration.ofSeconds(60);
    private static final List<String> ENGINE_RANKING = List.of("google", "bing", "duckduckgo");

    private final ObjectMapper objectMapper;
    private final SearxngProcessManager processManager;
    private final GlobalSettingService globalSettingService;
    private final RestClient restClient = createRestClient();
    private final HttpClient imageClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(4))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();
    private final HttpClient videoClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(8))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();
    private final Map<String, Set<String>> engineCatalog = new ConcurrentHashMap<>();
    private final Map<String, CachedSearch> searchCache = new ConcurrentHashMap<>();
    private final Map<String, CompletableFuture<String>> inFlightSearches = new ConcurrentHashMap<>();
    private final Map<String, SeenSearchResults> seenSearchResults = new ConcurrentHashMap<>();
    private static final Duration SEARCH_CACHE_TTL = Duration.ofMinutes(5);
    private static final Duration SEEN_RESULTS_TTL = Duration.ofMinutes(15);

    @Value("${harnness.openserp.url:}")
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
        CompletableFuture<String> future = inFlightSearches.computeIfAbsent(
                key, ignored -> CompletableFuture.supplyAsync(() -> executeSearch(request)));
        try {
            String response = future.join();
            searchCache.put(
                    key, new CachedSearch(response, java.time.Instant.now().plus(SEARCH_CACHE_TTL)));
            return onlyNewResults(modelCallId, response);
        } finally {
            inFlightSearches.remove(key, future);
        }
    }

    public String searchImages(ImageSearchRequest request) {
        if (request == null || request.query() == null || request.query().isBlank()) {
            throw new IllegalArgumentException("An image search query is required");
        }
        if (baseUrl == null || baseUrl.isBlank()) {
            throw new IllegalStateException("OpenSERP is not configured. Set OPENSERP_URL.");
        }
        int limit =
                Math.max(MIN_RESULTS, Math.min(request.limit() == null ? MIN_RESULTS : request.limit(), MAX_RESULTS));
        UriComponentsBuilder uri = UriComponentsBuilder.fromUriString(baseUrl.trim())
                .path("/mega/image")
                .queryParam("text", request.query().trim())
                .queryParam("limit", limit)
                .queryParam("format", "json");
        if (request.language() != null && !request.language().isBlank()) {
            uri.queryParam("lang", request.language().trim().toUpperCase());
        }
        JsonNode response = restClient
                .get()
                .uri(URI.create(uri.build().encode().toUriString()))
                .retrieve()
                .body(JsonNode.class);
        if (response == null || !response.path("results").isArray()) {
            throw new IllegalStateException("OpenSERP returned no image results");
        }
        ArrayNode results = objectMapper.createArrayNode();
        response.path("results").forEach(raw -> {
            JsonNode imageData = raw.path("image");
            JsonNode sourceData = raw.path("source");
            String imageUrl = firstText(raw, "img_src", "image_url", "thumbnail_src");
            if (imageUrl.isBlank()) imageUrl = imageData.path("url").asText("");
            String sourceUrl = firstText(raw, "url", "source_url");
            if (sourceUrl.isBlank()) sourceUrl = sourceData.path("page_url").asText("");
            if (imageUrl.isBlank()) return;
            ObjectNode image = results.addObject();
            image.put("title", firstText(raw, "title"));
            if (!imageUrl.isBlank()) image.put("imageUrl", imageUrl);
            String thumbnail = firstText(raw, "thumbnail_src", "thumbnail", "thumbnail_url");
            if (thumbnail.isBlank()) thumbnail = imageData.path("thumbnail").asText("");
            if (!thumbnail.isBlank()) image.put("thumbnailUrl", thumbnail);
            if (!sourceUrl.isBlank()) image.put("sourcePageUrl", sourceUrl);
            if (!sourceUrl.isBlank()) {
                String domain = sourceData.path("domain").asText("");
                if (domain.isBlank()) domain = URI.create(sourceUrl).getHost();
                if (domain != null && !domain.isBlank()) image.put("domain", domain);
            }
            String resolution = firstText(raw, "resolution", "size");
            if (!resolution.isBlank()) image.put("resolution", resolution);
        });
        try {
            ObjectNode result = objectMapper.createObjectNode();
            result.put("query", request.query().trim());
            ArrayNode accessibleResults = objectMapper.createArrayNode();
            results.forEach(image -> {
                String imageUrl = image.path("imageUrl").asText("");
                if (!imageUrl.isBlank() && isAccessibleImage(imageUrl)) accessibleResults.add(image);
            });
            result.set("results", accessibleResults);
            return objectMapper.writeValueAsString(result);
        } catch (JacksonException exception) {
            throw new IllegalStateException("Unable to serialize image search results", exception);
        }
    }

    private boolean isAccessibleImage(String value) {
        try {
            URI uri = URI.create(value);
            if (!"http".equalsIgnoreCase(uri.getScheme()) && !"https".equalsIgnoreCase(uri.getScheme())) return false;
            HttpRequest request = HttpRequest.newBuilder(uri)
                    .timeout(Duration.ofSeconds(5))
                    .header("User-Agent", "HarnnessImageSearch/1.0")
                    .method("HEAD", HttpRequest.BodyPublishers.noBody())
                    .build();
            HttpResponse<Void> response = imageClient.send(request, HttpResponse.BodyHandlers.discarding());
            if (response.statusCode() >= 400) {
                request = HttpRequest.newBuilder(uri)
                        .timeout(Duration.ofSeconds(5))
                        .header("User-Agent", "HarnnessImageSearch/1.0")
                        .header("Range", "bytes=0-0")
                        .GET()
                        .build();
                response = imageClient.send(request, HttpResponse.BodyHandlers.discarding());
            }
            if (response.statusCode() < 200 || response.statusCode() >= 400) return false;
            String contentType =
                    response.headers().firstValue("content-type").orElse("").toLowerCase(Locale.ROOT);
            return contentType.isBlank()
                    || contentType.startsWith("image/")
                    || contentType.startsWith("application/octet-stream");
        } catch (Exception exception) {
            return false;
        }
    }

    public String searchVideos(VideoSearchRequest request) {
        if (request == null || request.query() == null || request.query().isBlank()) {
            throw new IllegalArgumentException("A video search query is required");
        }
        int limit =
                Math.max(MIN_RESULTS, Math.min(request.limit() == null ? MIN_RESULTS : request.limit(), MAX_RESULTS));
        String query = request.query().trim();
        int page = request.page() == null || request.page() < 1 ? 1 : request.page();
        String timeRange =
                normalizeVideoFilter(request.timeRange(), Set.of("any", "day", "week", "month", "year"), "any");
        String sort = normalizeVideoFilter(request.sort(), Set.of("relevance", "newest", "oldest"), "relevance");
        String requestedDomain = requestedVideoDomain(query);
        String providerQuery = requestedDomain == null ? query : addSiteConstraint(query, requestedDomain);
        List<CompletableFuture<List<ObjectNode>>> searches = List.of(
                fetchVideoSearch(
                        "google",
                        "https://www.google.com/search",
                        providerQuery,
                        query,
                        requestedDomain,
                        request.language(),
                        page,
                        timeRange,
                        sort),
                fetchVideoSearch(
                        "bing",
                        "https://www.bing.com/videos/search",
                        providerQuery,
                        query,
                        requestedDomain,
                        request.language(),
                        page,
                        timeRange,
                        sort),
                fetchVideoSearch(
                        "duckduckgo",
                        "https://html.duckduckgo.com/html/",
                        providerQuery,
                        query,
                        requestedDomain,
                        request.language(),
                        page,
                        timeRange,
                        sort));

        Map<String, ObjectNode> unique = new java.util.LinkedHashMap<>();
        searches.forEach(search -> {
            try {
                search.join()
                        .forEach(video ->
                                unique.putIfAbsent(video.path("videoUrl").asText(), video));
            } catch (Exception exception) {
                log.warn(
                        "Video search provider failed",
                        exception.getCause() == null ? exception : exception.getCause());
            }
        });
        List<ObjectNode> ordered = new java.util.ArrayList<>(unique.values());
        if ("oldest".equals(sort)) java.util.Collections.reverse(ordered);
        ArrayNode videos = objectMapper.createArrayNode();
        ordered.stream().limit(limit).forEach(videos::add);
        try {
            ObjectNode result = objectMapper.createObjectNode();
            result.put("query", query);
            result.put("page", page);
            result.put("timeRange", timeRange);
            result.put("sort", sort);
            result.set("results", videos);
            return objectMapper.writeValueAsString(result);
        } catch (JacksonException exception) {
            throw new IllegalStateException("Unable to serialize video search results", exception);
        }
    }

    private CompletableFuture<List<ObjectNode>> fetchVideoSearch(
            String engine,
            String endpoint,
            String providerQuery,
            String relevanceQuery,
            String requestedDomain,
            String language,
            int page,
            String timeRange,
            String sort) {
        UriComponentsBuilder uri = UriComponentsBuilder.fromUriString(endpoint)
                .queryParam("q", providerQuery)
                .queryParam("text", providerQuery);
        if ("google".equals(engine)) {
            uri.queryParam("tbm", "vid").queryParam("start", (page - 1) * 10);
            String googleRange = googleTimeRange(timeRange);
            if (!googleRange.isBlank()) uri.queryParam("tbs", googleRange);
        }
        if ("bing".equals(engine)) {
            uri.queryParam("first", (page - 1) * 10 + 1);
            String bingRange = bingTimeRange(timeRange);
            if (!bingRange.isBlank()) uri.queryParam("filters", bingRange);
        }
        if ("duckduckgo".equals(engine)) {
            uri.queryParam("ia", "videos").queryParam("iax", "videos").queryParam("s", (page - 1) * 30);
            if (!"any".equals(timeRange)) uri.queryParam("df", timeRange.substring(0, 1));
        }
        if (language != null
                && !language.isBlank()
                && !Set.of("any", "all", "auto").contains(language.trim().toLowerCase(Locale.ROOT))) {
            uri.queryParam("hl", language.trim());
        }
        HttpRequest request = HttpRequest.newBuilder(
                        URI.create(uri.build().encode().toUriString()))
                .timeout(Duration.ofSeconds(20))
                .header("User-Agent", "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 Chrome/131 Safari/537.36")
                .header("Accept", "text/html,application/xhtml+xml")
                .GET()
                .build();
        return videoClient
                .sendAsync(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8))
                .thenApply(response -> response.statusCode() >= 200 && response.statusCode() < 400
                        ? parseVideoResults(engine, response.body(), relevanceQuery, requestedDomain)
                        : List.<ObjectNode>of())
                .exceptionally(exception -> {
                    log.warn("{} video search request failed: {}", engine, exception.getMessage());
                    return List.<ObjectNode>of();
                });
    }

    private String normalizeVideoFilter(String value, Set<String> allowed, String fallback) {
        String normalized = value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
        return allowed.contains(normalized) ? normalized : fallback;
    }

    private String googleTimeRange(String timeRange) {
        return switch (timeRange) {
            case "day" -> "qdr:d";
            case "week" -> "qdr:w";
            case "month" -> "qdr:m";
            case "year" -> "qdr:y";
            default -> "";
        };
    }

    private String bingTimeRange(String timeRange) {
        return switch (timeRange) {
            case "day" -> "ex1:\"ez1\"";
            case "week" -> "ex1:\"ez2\"";
            case "month" -> "ex1:\"ez3\"";
            case "year" -> "ex1:\"ez4\"";
            default -> "";
        };
    }

    private List<ObjectNode> parseVideoResults(String engine, String html, String query, String requestedDomain) {
        Document document = Jsoup.parse(html);
        Map<String, ObjectNode> videos = new java.util.LinkedHashMap<>();
        for (org.jsoup.nodes.Element anchor : document.select("a[href]")) {
            String url = normalizeSearchUrl(anchor.attr("href"));
            if (!isVideoPage(url)) continue;
            if (!matchesRequestedDomain(url, requestedDomain)) continue;
            String title = anchor.attr("title");
            if (title.isBlank()) title = anchor.select("h3").text();
            if (title.isBlank()) title = anchor.text();
            if (title.isBlank())
                title = anchor.parent().select("h3,[aria-label]").text();
            title = title.trim().replaceAll("\\s+", " ");
            if (title.isBlank() || !isRelevantVideo(title, query)) continue;
            ObjectNode video = objectMapper.createObjectNode();
            video.put("title", title);
            video.put("videoUrl", url);
            video.put("sourcePageUrl", url);
            String domain = URI.create(url).getHost();
            if (domain != null) video.put("domain", domain);
            video.put("engine", engine);
            org.jsoup.nodes.Element image = anchor.selectFirst("img[src], img[data-src]");
            String thumbnail =
                    image == null ? "" : image.hasAttr("data-src") ? image.attr("data-src") : image.attr("src");
            if (thumbnail.startsWith("http")) video.put("thumbnailUrl", thumbnail);
            videos.putIfAbsent(url, video);
        }
        parseEmbeddedVideoResults(engine, html, query, requestedDomain, videos);
        return List.copyOf(videos.values());
    }

    private void parseEmbeddedVideoResults(
            String engine, String html, String query, String requestedDomain, Map<String, ObjectNode> videos) {
        String source = html.replace("&quot;", "\"")
                .replace("&amp;", "&")
                .replace("\\u0026", "&")
                .replace("\\/", "/");
        Matcher bingVideos =
                Pattern.compile("\\\"murl\\\"\\s*:\\s*\\\"([^\\\"]+)\\\"").matcher(source);
        while (bingVideos.find()) {
            String url = normalizeSearchUrl(unescapeEmbedded(bingVideos.group(1)));
            if (!isVideoPage(url)) continue;
            if (!matchesRequestedDomain(url, requestedDomain)) continue;
            int end = Math.min(source.length(), bingVideos.end() + 1800);
            String context = source.substring(bingVideos.end(), end);
            String title = embeddedValue(context, "vt");
            String thumbnail =
                    embeddedValue(source.substring(Math.max(0, bingVideos.start() - 1400), bingVideos.start()), "turl");
            addEmbeddedVideo(engine, videos, url, title, thumbnail, query);
        }

        Matcher directVideos = Pattern.compile(
                        "https?://(?:www\\.)?(?:youtube\\.com/watch\\?[^\\\"'\\\\\\s<>]+|youtu\\.be/[^\\\"'\\\\\\s<>]+|vimeo\\.com/[^\\\"'\\\\\\s<>]+|dailymotion\\.com/video/[^\\\"'\\\\\\s<>]+)")
                .matcher(source);
        while (directVideos.find()) {
            String url = normalizeSearchUrl(unescapeEmbedded(directVideos.group()));
            if (isVideoPage(url) && matchesRequestedDomain(url, requestedDomain)) {
                addEmbeddedVideo(engine, videos, url, "", "", query);
            }
        }
    }

    private void addEmbeddedVideo(
            String engine, Map<String, ObjectNode> videos, String url, String title, String thumbnail, String query) {
        if (url.isBlank() || videos.containsKey(url) || title.isBlank() || !isRelevantVideo(title, query)) return;
        ObjectNode video = objectMapper.createObjectNode();
        video.put("title", title.trim().replaceAll("\\s+", " "));
        video.put("videoUrl", url);
        video.put("sourcePageUrl", url);
        String domain = URI.create(url).getHost();
        if (domain != null) video.put("domain", domain);
        video.put("engine", engine);
        if (thumbnail.startsWith("http")) video.put("thumbnailUrl", thumbnail);
        videos.put(url, video);
    }

    private String embeddedValue(String value, String key) {
        Matcher matcher = Pattern.compile("\\\"" + key + "\\\"\\s*:\\s*\\\"([^\\\"]*)\\\"")
                .matcher(value);
        return matcher.find() ? unescapeEmbedded(matcher.group(1)) : "";
    }

    private String unescapeEmbedded(String value) {
        return value.replace("\\/", "/")
                .replace("\\u0026", "&")
                .replace("&amp;", "&")
                .replace("&quot;", "\"");
    }

    private boolean isRelevantVideo(String title, String query) {
        Set<String> queryWords = wordSet(normalizedWords(query));
        queryWords.removeAll(Set.of(
                "a",
                "an",
                "and",
                "are",
                "as",
                "at",
                "by",
                "de",
                "del",
                "el",
                "en",
                "for",
                "from",
                "la",
                "las",
                "los",
                "of",
                "on",
                "or",
                "para",
                "the",
                "to",
                "un",
                "una",
                "y",
                "with",
                "video",
                "videos",
                "tutorial",
                "watch",
                "site",
                "com",
                "org",
                "net",
                "tiktok",
                "youtube",
                "youtu",
                "vimeo",
                "dailymotion",
                "twitch",
                "rumble",
                "ted"));
        if (queryWords.isEmpty()) return true;
        Set<String> titleWords = wordSet(normalizedWords(title));
        long matches = queryWords.stream().filter(titleWords::contains).count();
        String normalizedTitle = normalizedWords(title);
        String normalizedQuery = normalizedWords(query);
        if (normalizedTitle.contains(normalizedQuery)) return true;
        return matches >= (queryWords.size() == 1 ? 1 : 2);
    }

    private String requestedVideoDomain(String query) {
        String normalized = query.toLowerCase(Locale.ROOT);
        Matcher site = Pattern.compile("(?:^|\\s)site:((?:www\\.)?[^\\s]+)").matcher(normalized);
        if (site.find()) return normalizeDomain(site.group(1));
        for (String platform : List.of("tiktok", "youtube", "vimeo", "dailymotion", "twitch", "rumble")) {
            if (wordSet(normalizedWords(query)).contains(platform)) return platform + ".com";
        }
        return null;
    }

    private String addSiteConstraint(String query, String domain) {
        if (query.toLowerCase(Locale.ROOT).contains("site:")) return query;
        return "site:" + domain + " " + query;
    }

    private boolean matchesRequestedDomain(String url, String requestedDomain) {
        if (requestedDomain == null) return true;
        try {
            String host = normalizeDomain(URI.create(url).getHost());
            return host.equals(requestedDomain) || host.endsWith("." + requestedDomain);
        } catch (Exception exception) {
            return false;
        }
    }

    private String normalizeDomain(String value) {
        String domain = value == null ? "" : value.toLowerCase(Locale.ROOT).trim();
        if (domain.startsWith("www.")) domain = domain.substring(4);
        int path = domain.indexOf('/');
        return path >= 0 ? domain.substring(0, path) : domain;
    }

    private String normalizeSearchUrl(String value) {
        if (value == null || value.isBlank()) return "";
        try {
            URI uri = URI.create(value);
            String query = uri.getRawQuery();
            if (query != null) {
                for (String part : query.split("&")) {
                    int separator = part.indexOf('=');
                    if (separator > 0
                            && (part.startsWith("q=") || part.startsWith("uddg=") || part.startsWith("url="))) {
                        return URLDecoder.decode(part.substring(separator + 1), StandardCharsets.UTF_8);
                    }
                }
            }
            return uri.isAbsolute() ? uri.toString() : "";
        } catch (Exception exception) {
            return "";
        }
    }

    private boolean isVideoPage(String value) {
        try {
            String host = URI.create(value).getHost();
            if (host == null) return false;
            host = host.toLowerCase(Locale.ROOT);
            return host.equals("youtube.com")
                    || host.endsWith(".youtube.com")
                    || host.equals("youtu.be")
                    || host.equals("vimeo.com")
                    || host.endsWith(".vimeo.com")
                    || host.equals("dailymotion.com")
                    || host.endsWith(".dailymotion.com")
                    || host.equals("twitch.tv")
                    || host.endsWith(".twitch.tv")
                    || host.equals("tiktok.com")
                    || host.endsWith(".tiktok.com")
                    || host.equals("rumble.com")
                    || host.endsWith(".rumble.com")
                    || host.equals("ted.com")
                    || host.endsWith(".ted.com");
        } catch (Exception exception) {
            return false;
        }
    }

    private String executeSearch(SearchRequest request) {
        if (request == null || request.query() == null || request.query().isBlank()) {
            throw new IllegalArgumentException("A search query is required");
        }
        if (baseUrl == null || baseUrl.isBlank()) {
            throw new IllegalStateException("OpenSERP is not configured. Set OPENSERP_URL.");
        }

        int requestedResults =
                Math.max(MIN_RESULTS, Math.min(request.limit() == null ? MIN_RESULTS : request.limit(), MAX_RESULTS));
        int page = request.page() == null || request.page() < 1 ? 1 : request.page();
        String requestId = UUID.randomUUID().toString().substring(0, 8);
        ArrayNode combinedResults = objectMapper.createArrayNode();
        Set<String> pageUrls = new HashSet<>();

        log.info("Search {} ensuring persistent OpenSERP is ready", requestId);
        processManager.start();
        List<String> engines = selectedEngineList(request);
        for (String engine : engines) {
            log.info("Search {} trying OpenSERP engine {}", requestId, engine);
            for (int pageOffset = 0; pageOffset < MAX_SEARCH_PAGES; pageOffset++) {
                int currentPage = page + pageOffset;
                URI searchUri = buildSearchUri(request, requestedResults, currentPage, engine);
                log.info("Search {} requesting OpenSERP {} results page {}", requestId, engine, currentPage);
                JsonNode response;
                try {
                    response = restClient.get().uri(searchUri).retrieve().body(JsonNode.class);
                } catch (RestClientException exception) {
                    log.warn(
                            "Search {} could not retrieve OpenSERP {} page {}: {}",
                            requestId,
                            engine,
                            currentPage,
                            exception.getMessage());
                    recordErrorResponseHealth(exception);
                    break;
                }
                if (response == null) throw new IllegalStateException("OpenSERP returned an empty response");
                updateEngineHealth(response);
                int rawCount = response.path("results").size();
                if (response.path("results").isArray()) {
                    response.path("results").forEach(result -> {
                        String normalizedUrl =
                                normalizedResultUrl(result.path("url").asText(""));
                        if (!normalizedUrl.isBlank() && pageUrls.add(normalizedUrl)) {
                            combinedResults.add(result);
                        }
                    });
                }
                log.info(
                        "Search {} received {} OpenSERP {} results on page {}; accumulated {} unique candidates",
                        requestId,
                        rawCount,
                        engine,
                        currentPage,
                        combinedResults.size());
                if (combinedResults.size() >= requestedResults) break;
            }
            if (combinedResults.size() >= requestedResults) break;
        }
        if (combinedResults.isEmpty()) {
            throw new IllegalStateException("OpenSERP search failed across all selected engines");
        }
        return compactResults(requestId, request, combinedResults, requestedResults);
    }

    private URI buildSearchUri(SearchRequest request, int requestedResults, int page, String engines) {
        UriComponentsBuilder uri = UriComponentsBuilder.fromUriString(baseUrl.trim())
                .path("/mega/search")
                .queryParam("text", request.query().trim())
                .queryParam("limit", requestedResults)
                .queryParam("start", Math.max(0, (page - 1) * requestedResults))
                .queryParam("format", "json");
        if (request.language() != null && !request.language().isBlank())
            uri.queryParam("lang", request.language().trim().toUpperCase());
        if (!engines.isBlank()) uri.queryParam("engines", engines);
        return URI.create(uri.build().encode().toUriString());
    }

    private String compactResults(String requestId, SearchRequest request, ArrayNode results, int requestedResults) {
        try {
            ObjectNode payload = objectMapper.createObjectNode();
            payload.put("query", request.query().trim());
            payload.set("results", compactAndCluster(results, requestedResults));
            log.info("Search {} returning compact candidates from {} accumulated results", requestId, results.size());
            return objectMapper.writeValueAsString(payload);
        } catch (JacksonException exception) {
            throw new IllegalStateException("Unable to serialize compact search results", exception);
        }
    }

    private ArrayNode compactAndCluster(ArrayNode rawResults, int requestedResults) {
        ArrayNode compact = objectMapper.createArrayNode();
        for (JsonNode raw : rawResults) {
            String url = normalizedResultUrl(raw.path("url").asText(""));
            if (url.isBlank()) continue;
            ObjectNode candidate = objectMapper.createObjectNode();
            candidate.put("title", firstText(raw, "title"));
            candidate.put("url", url);
            candidate.put("domain", URI.create(url).getHost());
            candidate.put("snippet", trimSnippet(firstText(raw, "snippet", "content")));
            String publishedAt = firstText(raw, "publishedDate", "published_date", "publishedAt");
            if (!publishedAt.isBlank()) candidate.put("publishedAt", publishedAt);
            String source = firstText(raw, "engine");
            if (!source.isBlank()) candidate.put("source", source);
            candidate.put("rank", compact.size() + 1);

            ObjectNode duplicate = findDuplicate(compact, candidate);
            if (duplicate == null) {
                compact.add(candidate);
            } else {
                mergeDuplicate(duplicate, candidate);
            }
        }
        while (compact.size() > requestedResults) compact.remove(compact.size() - 1);
        return compact;
    }

    private ObjectNode findDuplicate(ArrayNode candidates, ObjectNode candidate) {
        for (JsonNode existing : candidates) {
            if (!(existing instanceof ObjectNode object)) continue;
            if (normalizedResultUrl(existing.path("url").asText(""))
                    .equals(candidate.path("url").asText(""))) {
                return object;
            }
            String existingTitle = normalizedWords(existing.path("title").asText(""));
            String candidateTitle = normalizedWords(candidate.path("title").asText(""));
            if (!existingTitle.isBlank() && existingTitle.equals(candidateTitle)) return object;
            if (similarity(
                                    existingTitle + " "
                                            + normalizedWords(
                                                    existing.path("snippet").asText("")),
                                    candidateTitle + " "
                                            + normalizedWords(
                                                    candidate.path("snippet").asText("")))
                            >= 0.82
                    && similarity(existingTitle, candidateTitle) >= 0.65) return object;
        }
        return null;
    }

    private void mergeDuplicate(ObjectNode existing, ObjectNode candidate) {
        String existingUrl = existing.path("url").asText("");
        String candidateUrl = candidate.path("url").asText("");
        ArrayNode related = existing.withArray("relatedSources");
        if (isSearchRedirect(existingUrl) && !isSearchRedirect(candidateUrl)) {
            related.add(existingUrl);
            existing.put("url", candidateUrl);
            existing.put("domain", candidate.path("domain").asText(""));
            if (!candidate.path("snippet").asText("").isBlank()) {
                existing.put("snippet", candidate.path("snippet").asText(""));
            }
        } else if (!candidateUrl.equals(existingUrl)) {
            related.add(candidateUrl);
        }
        duplicateCount(existing);
    }

    private void duplicateCount(ObjectNode result) {
        result.put("duplicateCount", result.path("duplicateCount").asInt(1) + 1);
    }

    private boolean isSearchRedirect(String value) {
        try {
            String host = URI.create(value).getHost();
            if (host == null) return false;
            host = host.toLowerCase(Locale.ROOT);
            return host.equals("google.com")
                    || host.endsWith(".google.com")
                    || host.equals("baidu.com")
                    || host.endsWith(".baidu.com")
                    || host.equals("bing.com")
                    || host.endsWith(".bing.com");
        } catch (RuntimeException ignored) {
            return false;
        }
    }

    private double similarity(String left, String right) {
        Set<String> leftWords = wordSet(left);
        Set<String> rightWords = wordSet(right);
        if (leftWords.isEmpty() || rightWords.isEmpty()) return 0;
        Set<String> intersection = new HashSet<>(leftWords);
        intersection.retainAll(rightWords);
        Set<String> union = new HashSet<>(leftWords);
        union.addAll(rightWords);
        return union.isEmpty() ? 0 : (double) intersection.size() / union.size();
    }

    private Set<String> wordSet(String value) {
        if (value == null || value.isBlank()) return Set.of();
        return new HashSet<>(java.util.Arrays.asList(value.trim().split("\\s+")));
    }

    private String normalizedWords(String value) {
        return value == null
                ? ""
                : value.toLowerCase(Locale.ROOT)
                        .replaceAll("[^\\p{L}\\p{N}]+", " ")
                        .trim()
                        .replaceAll("\\s+", " ");
    }

    private String firstText(JsonNode node, String... names) {
        for (String name : names) {
            String value = node.path(name).asText("").trim();
            if (!value.isBlank()) return value;
        }
        return "";
    }

    private String trimSnippet(String value) {
        if (value.length() <= 500) return value;
        return value.substring(0, 500).trim() + "...";
    }

    private String cacheKey(SearchRequest request) {
        if (request == null) return "null";
        return String.join(
                "\u0000",
                String.valueOf(request.query()),
                String.valueOf(request.categories()),
                String.valueOf(request.language()),
                String.valueOf(request.page()),
                String.valueOf(request.limit()),
                String.valueOf(request.safeSearch()),
                String.valueOf(request.rss()));
    }

    private synchronized String onlyNewResults(String modelCallId, String response) {
        Instant now = Instant.now();
        seenSearchResults
                .entrySet()
                .removeIf(entry -> !entry.getValue().expiresAt().isAfter(now));
        SeenSearchResults state = seenSearchResults.computeIfAbsent(
                modelCallId, ignored -> new SeenSearchResults(new LinkedHashSet<>(), now.plus(SEEN_RESULTS_TTL)));
        try {
            JsonNode parsed = objectMapper.readTree(response);
            if (!(parsed instanceof ObjectNode object)
                    || !object.path("results").isArray()) return response;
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
            String query = uri.getQuery();
            if (query != null)
                query = java.util.Arrays.stream(query.split("&"))
                        .filter(part -> !part.toLowerCase(Locale.ROOT).startsWith("utm_")
                                && !part.toLowerCase(Locale.ROOT).startsWith("fbclid=")
                                && !part.toLowerCase(Locale.ROOT).startsWith("gclid="))
                        .collect(java.util.stream.Collectors.joining("&"));
            String path = uri.getPath() == null ? "" : uri.getPath().replaceAll("/+$", "");
            return new URI(
                            uri.getScheme().toLowerCase(),
                            null,
                            uri.getHost().toLowerCase(),
                            uri.getPort(),
                            path,
                            query == null || query.isBlank() ? null : query,
                            null)
                    .toString();
        } catch (Exception ignored) {
            return "";
        }
    }

    private JsonNode rssToJson(String xml) {
        if (xml == null || xml.isBlank()) throw new IllegalStateException("OpenSERP returned an empty RSS response");
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            factory.setXIncludeAware(false);
            factory.setExpandEntityReferences(false);
            Element channel = (Element) factory.newDocumentBuilder()
                    .parse(new java.io.ByteArrayInputStream(xml.getBytes(java.nio.charset.StandardCharsets.UTF_8)))
                    .getElementsByTagName("channel")
                    .item(0);
            ObjectNode response = objectMapper.createObjectNode();
            ArrayNode results = objectMapper.createArrayNode();
            NodeList items = channel == null ? null : channel.getElementsByTagName("item");
            if (items != null) {
                for (int index = 0; index < items.getLength(); index++) {
                    Element item = (Element) items.item(index);
                    ObjectNode result = objectMapper.createObjectNode();
                    result.put("title", rssText(item, "title"));
                    result.put("url", rssText(item, "link"));
                    result.put("snippet", rssText(item, "description"));
                    result.put("publishedDate", rssText(item, "pubDate"));
                    results.add(result);
                }
            }
            response.set("results", results);
            return response;
        } catch (Exception exception) {
            throw new IllegalStateException("Unable to parse OpenSERP RSS response", exception);
        }
    }

    private String rssText(Element parent, String tagName) {
        NodeList nodes = parent.getElementsByTagName(tagName);
        return nodes.getLength() == 0 ? "" : nodes.item(0).getTextContent().trim();
    }

    private static RestClient createRestClient() {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(5));
        requestFactory.setReadTimeout(OPEN_SERP_READ_TIMEOUT);
        return RestClient.builder().requestFactory(requestFactory).build();
    }

    private void updateEngineHealth(JsonNode response) {
        Set<String> successful = new HashSet<>();
        Map<String, String> failed = new java.util.HashMap<>();
        JsonNode metadata = response.get("meta");
        if (metadata != null) {
            metadata.path("engines_responded").forEach(engine -> {
                String name = engine.asText("").trim();
                if (!name.isBlank()) successful.add(name);
            });
            metadata.path("engines_failed").forEach(engine -> {
                String name = engine.asText("").trim();
                if (!name.isBlank()) failed.put(name, "failed");
            });
            metadata.path("engine_errors").forEach(error -> {
                String name = error.path("engine").asText("").trim();
                String reason = error.path("error").asText("failed").trim();
                if (!name.isBlank()) failed.put(name, reason);
            });
        }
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
                String engine = item.isArray() && item.size() > 0
                        ? item.get(0).asText("").trim()
                        : item.asText("").trim();
                String reason = item.isArray() && item.size() > 1 ? item.get(1).asText("unavailable") : "unavailable";
                if (!engine.isBlank()) failed.put(engine, reason);
            });
        }
        globalSettingService.recordEngineResults(successful, failed);
    }

    private void recordErrorResponseHealth(RestClientException exception) {
        if (!(exception instanceof RestClientResponseException responseException)) return;
        String body = responseException.getResponseBodyAsString();
        if (body == null || body.isBlank()) return;
        try {
            updateEngineHealth(objectMapper.readTree(body));
        } catch (JacksonException ignored) {
            log.debug("OpenSERP error response was not JSON; engine health was not updated");
        }
    }

    private void loadEngineCatalog() {
        if (!engineCatalog.isEmpty()) return;
        synchronized (engineCatalog) {
            if (!engineCatalog.isEmpty()) return;
            try {
                JsonNode config = restClient
                        .get()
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
                log.info("Loaded {} enabled OpenSERP engines into the search catalog", engineCatalog.size());
            } catch (RuntimeException exception) {
                log.warn("Unable to load the OpenSERP engine catalog; using default engine selection");
            }
        }
    }

    private List<String> selectedEngineList(SearchRequest request) {
        Set<String> disabled = globalSettingService.disabledEngines();
        return ENGINE_RANKING.stream()
                .filter(engine -> !disabled.contains(engine))
                .toList();
    }

    public record SearchRequest(
            String query,
            String categories,
            String language,
            Integer page,
            Integer limit,
            Integer safeSearch,
            Boolean rss) {}

    public record ImageSearchRequest(String query, String language, Integer limit) {}

    public record VideoSearchRequest(
            String query, String language, Integer limit, Integer page, String timeRange, String sort) {}

    private record CachedSearch(String response, java.time.Instant expiresAt) {}

    private record SeenSearchResults(Set<String> urls, Instant expiresAt) {}
}
