package com.example.harnness.Tools.Native;

import lombok.RequiredArgsConstructor;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.function.FunctionToolCallback;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class WebTools {
    private final SearxngSearchService search;
    private final WebFetchService webFetchService;

    ToolCallback web(String modelCallId) {
        return FunctionToolCallback.builder(
                        "native_search_web",
                        (SearxngSearchService.SearchRequest request) -> search.search(request, modelCallId))
                .description(
                        "Find current information with OpenSERP. Search automatically uses the ranked fallback chain Google, then Bing, then DuckDuckGo when more candidates are needed or an engine fails. Returns compact candidate metadata only: title, URL, domain, short snippet, publication date, and source. Select the most relevant URL, then use native_web_fetch to read its page. Duplicate or syndicated results are grouped when possible. Set language, page, and limit (5-50, default 5).")
                .inputType(SearxngSearchService.SearchRequest.class)
                .build();
    }

    ToolCallback images() {
        return FunctionToolCallback.builder(
                        "native_search_images",
                        (SearxngSearchService.ImageSearchRequest request) -> search.searchImages(request))
                .description(
                        "Search the web for images through OpenSERP. Use the returned imageUrl for the selected image and follow the active system prompt for how the result must be presented. sourcePageUrl is only the webpage that contains the image and should be used as the attribution link, never as the image source. Returns image URLs, thumbnails, titles, source pages, domains, and resolution when available. Use this for finding existing images, not for generating new images. Set a precise query and optionally language and limit.")
                .inputType(SearxngSearchService.ImageSearchRequest.class)
                .build();
    }

    ToolCallback videos() {
        return FunctionToolCallback.builder(
                        "native_search_videos",
                        (SearxngSearchService.VideoSearchRequest request) -> search.searchVideos(request))
                .description(
                        "Search for videos through Google, Bing, and DuckDuckGo. Preserve all meaningful topical terms in query; do not broaden or replace an ambiguous query with a shorter term. Return video-page URLs, titles, thumbnails, domains, and the search engine. Use videoUrl as the watch-page link and thumbnailUrl for previews. Supports any language code (for example en, es, pt-BR, fr, de, ja, or zh); use language=any when no language restriction is desired. Also supports page, timeRange (any, day, week, month, year), and sort (relevance, newest, oldest). Newest preserves topical relevance and uses provider result order because provider date sorting can return unrelated videos; oldest is best-effort because providers rarely expose ascending publication-date search. Render selected results as Markdown links or video cards; do not treat sourcePageUrl as a media file.")
                .inputType(SearxngSearchService.VideoSearchRequest.class)
                .build();
    }

    ToolCallback webFetch(String name) {
        return FunctionToolCallback.builder(
                        name, (WebFetchService.WebFetchRequest request) -> webFetchService.fetch(request))
                .description(
                        "Fetch the exact public HTTP(S) page at the URL. Parameters: url is the page to fetch; responseMode=ai (default) returns a concise model-ready response, while responseMode=raw returns the document directly; format=text returns cleaned readable text, format=html returns raw HTML, and format=json returns raw JSON; timeout is the network timeout in seconds from 1 to 60, default 15. Text responses are capped at 12000 characters.")
                .inputType(WebFetchService.WebFetchRequest.class)
                .build();
    }
}
