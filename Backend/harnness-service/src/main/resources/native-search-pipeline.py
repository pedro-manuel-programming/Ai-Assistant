import asyncio
import contextlib
import ipaddress
import json
import math
import re
import socket
import sys
from collections import Counter
from datetime import datetime, timezone
from urllib.parse import parse_qsl, urlencode, urlsplit, urlunsplit
from urllib.request import Request, urlopen

from bs4 import BeautifulSoup
from crawl4ai import AsyncWebCrawler


TOKEN_PATTERN = re.compile(r"[a-z0-9]{2,}")
SHINGLE_SIZE = 5
JACCARD_DUPLICATE_THRESHOLD = 0.85
CONTAINMENT_DUPLICATE_THRESHOLD = 0.90
MMR_RELEVANCE_WEIGHT = 0.75
TRACKING_PARAMETERS = {"fbclid", "gclid", "mc_cid", "mc_eid"}
QUALITY_DOMAINS = {
    "apnews.com": 1.0,
    "bbc.com": 0.95,
    "bbc.co.uk": 0.95,
    "reuters.com": 1.0,
    "npr.org": 0.9,
    "theguardian.com": 0.85,
}


def tokens(value):
    return TOKEN_PATTERN.findall((value or "").lower())


def shingles(value):
    words = tokens(value)
    return {" ".join(words[index:index + SHINGLE_SIZE])
            for index in range(max(0, len(words) - SHINGLE_SIZE + 1))}


def similarity(left, right):
    if not left or not right:
        return 0.0, 0.0
    overlap = len(left & right)
    return overlap / len(left | right), overlap / min(len(left), len(right))


def normalized_url(value):
    try:
        parts = urlsplit(value)
        if parts.scheme not in {"http", "https"} or not parts.hostname:
            return None
        host = parts.hostname.lower()
        port = parts.port
        netloc = host if port in {None, 80, 443} else f"{host}:{port}"
        query = sorted(
            (key, item) for key, item in parse_qsl(parts.query, keep_blank_values=True)
            if not key.lower().startswith("utm_") and key.lower() not in TRACKING_PARAMETERS
        )
        return urlunsplit((parts.scheme.lower(), netloc, parts.path or "/", urlencode(query), ""))
    except (TypeError, ValueError):
        return None


def public_url(value):
    normalized = normalized_url(value)
    if not normalized:
        return False
    try:
        host = urlsplit(normalized).hostname
        addresses = {item[4][0] for item in socket.getaddrinfo(host, None)}
        return bool(addresses) and all(ipaddress.ip_address(address).is_global for address in addresses)
    except (OSError, ValueError):
        return False


def deduplicate(results):
    unique = {}
    for position, item in enumerate(results):
        url = normalized_url(item.get("url"))
        if not url or url in unique:
            continue
        copy = dict(item)
        copy["url"] = url
        copy["source_rank"] = position
        unique[url] = copy
    return list(unique.values())


def fallback_extract(url):
    request = Request(url, headers={"User-Agent": "Mozilla/5.0 HarnnessSearch/1.0"})
    with urlopen(request, timeout=5) as response:
        content_type = response.headers.get("Content-Type", "")
        if "html" not in content_type:
            return ""
        html = response.read(750_000).decode("utf-8", errors="ignore")
    return BeautifulSoup(html, "lxml").get_text(" ", strip=True)[:8000]


async def crawl_results(results, retry_count):
    semaphore = asyncio.Semaphore(5)
    status = Counter()
    async def crawl_one(item, crawler=None):
        if not await asyncio.to_thread(public_url, item.get("url")):
            status["invalid"] += 1
            return {**item, "crawled_content": item.get("content", ""), "crawl_status": "invalid"}
        async with semaphore:
            if crawler is not None:
                for attempt in range(retry_count + 1):
                    try:
                        page = await asyncio.wait_for(crawler.arun(url=item["url"]), timeout=8)
                        text = (page.markdown or "")[:8000]
                        if text:
                            status["crawled"] += 1
                            return {**item, "crawled_content": text, "crawl_status": "crawled"}
                    except Exception:
                        if attempt < retry_count:
                            await asyncio.sleep(0.2)
            try:
                text = await asyncio.to_thread(fallback_extract, item["url"])
                if text:
                    status["fallback"] += 1
                    return {**item, "crawled_content": text, "crawl_status": "fallback"}
            except Exception:
                pass
            status["failed"] += 1
            return {**item, "crawled_content": item.get("content", ""), "crawl_status": "failed"}

    try:
        async with AsyncWebCrawler() as crawler:
            crawled = await asyncio.gather(*(crawl_one(item, crawler) for item in results))
    except Exception:
        status["crawler_unavailable"] += 1
        crawled = await asyncio.gather(*(crawl_one(item) for item in results))
    return crawled, status


def bm25_scores(query_terms, documents):
    document_count = len(documents)
    average_length = sum(len(document) for document in documents) / max(document_count, 1)
    document_frequency = Counter(term for term in set(query_terms) for document in documents if term in document)
    scores = []
    for document in documents:
        frequencies = Counter(document)
        score = 0.0
        for term in set(query_terms):
            frequency = frequencies.get(term, 0)
            if not frequency:
                continue
            df = document_frequency[term]
            idf = math.log(1 + (document_count - df + 0.5) / (df + 0.5))
            denominator = frequency + 1.5 * (0.25 + 0.75 * len(document) / max(average_length, 1))
            score += idf * (frequency * 2.5 / denominator)
        scores.append(score)
    return scores


def freshness_score(item):
    value = item.get("publishedDate") or item.get("published_date") or item.get("date")
    if not value:
        return 0.0
    try:
        published = datetime.fromisoformat(str(value).replace("Z", "+00:00"))
        if published.tzinfo is None:
            published = published.replace(tzinfo=timezone.utc)
        age_days = max(0.0, (datetime.now(timezone.utc) - published).total_seconds() / 86400)
        return 1 / (1 + age_days)
    except (TypeError, ValueError):
        return 0.0


def source_quality(item):
    host = (urlsplit(item.get("url", "")).hostname or "").lower()
    for domain, score in QUALITY_DOMAINS.items():
        if host == domain or host.endswith("." + domain):
            return score
    return 0.5


def main():
    with open(sys.argv[1], encoding="utf-8") as source:
        payload = json.load(source)
    query = payload["query"]
    requested = max(1, min(int(payload.get("requestedResults", 10)), 100))
    crawl_percent = max(1, min(int(payload.get("crawlPercent", 70)), 100))
    output_percent = max(1, min(int(payload.get("outputPercent", 100)), 100))
    retry_count = max(0, min(int(payload.get("crawlRetries", 1)), 3))
    search = payload.get("search", {})
    candidates = deduplicate(search.get("results", [])[:requested])
    crawl_limit = max(1, math.ceil(len(candidates) * crawl_percent / 100)) if candidates else 0
    crawl_candidates = candidates[:crawl_limit]

    with contextlib.redirect_stdout(sys.stderr):
        crawled, crawl_status = asyncio.run(crawl_results(crawl_candidates, retry_count)) if crawl_candidates else ([], Counter())
    crawled_by_url = {item["url"]: item for item in crawled}
    ranked = []
    documents = []
    query_terms = tokens(query)
    for item in candidates:
        merged = crawled_by_url.get(item["url"], item)
        content = merged.get("crawled_content", merged.get("content", ""))
        title_terms = tokens(merged.get("title", ""))
        document = title_terms * 3 + tokens(content)
        documents.append(document)
        ranked.append((merged, content, title_terms))

    lexical_scores = bm25_scores(query_terms, documents)
    scored = []
    for (item, content, title_terms), lexical in zip(ranked, lexical_scores):
        title_match = len(set(query_terms) & set(title_terms)) / max(len(set(query_terms)), 1)
        rank_prior = 1 / (item.get("source_rank", 0) + 1)
        rank_score = lexical + title_match * 2 + freshness_score(item) + source_quality(item) + rank_prior * 0.25
        scored.append({"item": item, "content": content, "title_terms": title_terms,
                       "lexical": lexical, "score": rank_score,
                       "shingles": shingles(item.get("title", "") + " " + content)})

    scored.sort(key=lambda entry: entry["score"], reverse=True)
    unique = []
    duplicate_count = 0
    for candidate in scored:
        duplicate = False
        for kept in unique:
            jaccard, containment = similarity(candidate["shingles"], kept["shingles"])
            if jaccard >= JACCARD_DUPLICATE_THRESHOLD or containment >= CONTAINMENT_DUPLICATE_THRESHOLD:
                duplicate = True
                break
        if duplicate:
            duplicate_count += 1
        else:
            unique.append(candidate)

    selected = mmr_select(unique, requested)
    output = []
    for candidate in selected:
        item = candidate["item"]
        result = {key: value for key, value in item.items() if key not in {"crawled_content", "crawl_status", "source_rank"}}
        result["content"] = candidate["content"][:2000]
        result["rank_score"] = round(candidate["score"], 6)
        output.append(result)

    return_limit = min(len(output), max(1, math.ceil(requested * output_percent / 100)))
    diagnostics = {
        "requested": requested,
        "searxngResults": len(search.get("results", [])),
        "uniqueCandidates": len(candidates),
        "crawlAttempted": len(crawl_candidates),
        "crawlStatus": dict(crawl_status),
        "semanticDuplicatesRemoved": duplicate_count,
        "mmrSelected": len(output),
        "returned": return_limit,
    }
    print(json.dumps({"query": query, "results": output[:return_limit], "_diagnostics": diagnostics}, ensure_ascii=False))


def mmr_select(candidates, requested):
    if not candidates:
        return []
    scores = [candidate["score"] for candidate in candidates]
    minimum, maximum = min(scores), max(scores)
    span = max(maximum - minimum, 1e-9)
    for candidate in candidates:
        candidate["relevance"] = (candidate["score"] - minimum) / span

    selected = []
    remaining = list(candidates)
    while remaining and len(selected) < requested:
        def mmr_score(candidate):
            redundancy = max(
                (similarity(candidate["shingles"], chosen["shingles"])[0] for chosen in selected),
                default=0.0)
            return MMR_RELEVANCE_WEIGHT * candidate["relevance"] - (1 - MMR_RELEVANCE_WEIGHT) * redundancy

        best = max(remaining, key=mmr_score)
        selected.append(best)
        remaining.remove(best)
    return selected


if __name__ == "__main__":
    main()
