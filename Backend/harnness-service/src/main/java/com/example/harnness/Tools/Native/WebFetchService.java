package com.example.harnness.Tools.Native;

import com.example.harnness.GlobalSettings.GlobalSettingService;
import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.time.Duration;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

@Service
@Slf4j
@RequiredArgsConstructor
public class WebFetchService {
    private static final int MAX_TEXT_CHARACTERS = 12_000;
    private static final int MAX_RESPONSE_BYTES = 2_000_000;

    private final ObjectMapper objectMapper;
    private final PlaywrightFetchService playwrightFetchService;
    private final Crawl4aiSearchService crawl4aiSearchService;
    private final GlobalSettingService globalSettingService;

    public String fetch(WebFetchRequest request) {
        if (request == null || request.url() == null || request.url().isBlank()) {
            throw new IllegalArgumentException("A URL is required");
        }
        URI uri = validateUrl(request.url());
        String format = request.format() == null || request.format().isBlank()
                ? "text"
                : request.format().trim().toLowerCase(Locale.ROOT);
        if (!java.util.Set.of("text", "html", "json").contains(format)) {
            throw new IllegalArgumentException("format must be text, html, or json");
        }
        String responseMode =
                request.responseMode() == null || request.responseMode().isBlank()
                        ? "ai"
                        : request.responseMode().trim().toLowerCase(Locale.ROOT);
        if (!java.util.Set.of("ai", "raw").contains(responseMode)) {
            throw new IllegalArgumentException("responseMode must be ai or raw");
        }
        int timeout = request.timeout() == null ? 15 : Math.max(1, Math.min(request.timeout(), 60));
        PlaywrightFetchService.BrowserPage browserPage =
                playwrightFetchService.fetch(uri.toString(), Duration.ofSeconds(timeout));
        String raw = browserPage.html();
        if (raw.isBlank()) throw new IllegalStateException("The URL returned an empty response");
        if (raw.length() > MAX_RESPONSE_BYTES) throw new IllegalArgumentException("The response is too large to fetch");
        if ("raw".equals(responseMode) && !"text".equals(format)) return raw;
        Document document = Jsoup.parse(raw, uri.toString());
        document.select("script,style,noscript,svg,nav,header,footer,form,aside, 广告")
                .remove();
        Element main = document.selectFirst("main,article,[role=main]");
        String text =
                (main == null ? document : main).text().replaceAll("\\s+", " ").trim();
        if (text.isBlank()) text = raw.replaceAll("\\s+", " ").trim();
        if ("ai".equals(responseMode)) return aiResponse(uri, document.title(), text);
        if (text.length() <= MAX_TEXT_CHARACTERS) return text;
        return text.substring(0, MAX_TEXT_CHARACTERS) + "\n[Content truncated at " + MAX_TEXT_CHARACTERS
                + " characters.]";
    }

    private String aiResponse(URI uri, String title, String text) {
        try {
            ObjectNode search = objectMapper.createObjectNode();
            ArrayNode results = search.putArray("results");
            ObjectNode result = results.addObject();
            result.put("title", title);
            result.put("url", uri.toString());
            result.put("content", text.substring(0, Math.min(text.length(), MAX_TEXT_CHARACTERS)));
            return crawl4aiSearchService.rank(
                    "web-fetch",
                    uri.toString(),
                    objectMapper.writeValueAsString(search),
                    1,
                    globalSettingService.searchPolicy());
        } catch (RuntimeException exception) {
            log.warn("AI web fetch optimization failed for {}; returning cleaned text", uri, exception);
            if (text.length() <= MAX_TEXT_CHARACTERS) return text;
            return text.substring(0, MAX_TEXT_CHARACTERS) + "\n[Content truncated at " + MAX_TEXT_CHARACTERS
                    + " characters.]";
        }
    }

    private URI validateUrl(String value) {
        URI uri;
        try {
            uri = URI.create(value.trim());
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("Invalid URL", exception);
        }
        if (!("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()))
                || uri.getHost() == null
                || uri.getUserInfo() != null) {
            throw new IllegalArgumentException("Only public HTTP(S) URLs are supported");
        }
        try {
            for (InetAddress address : InetAddress.getAllByName(uri.getHost())) {
                if (isPrivate(address)) {
                    throw new IllegalArgumentException("Private or local URLs are not supported");
                }
            }
        } catch (UnknownHostException exception) {
            throw new IllegalArgumentException("Unable to resolve URL host", exception);
        }
        return uri;
    }

    private boolean isPrivate(InetAddress address) {
        return address.isAnyLocalAddress()
                || address.isLoopbackAddress()
                || address.isLinkLocalAddress()
                || address.isSiteLocalAddress()
                || address.isMulticastAddress();
    }

    public record WebFetchRequest(String url, String responseMode, String format, Integer timeout) {}
}
