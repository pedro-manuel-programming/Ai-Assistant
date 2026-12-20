package com.example.harnness.Models.Llm;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

public class ToolResultStore {
    private static final Duration TTL = Duration.ofMinutes(15);
    private static final int MAX_RESULTS = 100;
    private static final int MAX_TOTAL_CHARACTERS = 10_000_000;

    private final Map<String, Entry> entries = new LinkedHashMap<>();
    private int totalCharacters;

    public synchronized String put(String toolName, String response) {
        cleanup();
        String value = response == null ? "" : response;
        String hash = hash(toolName + "\u0000" + value + "\u0000" + Instant.now());
        while (entries.containsKey(hash)) hash = hash(hash + "\u0000");
        entries.put(hash, new Entry(toolName, value, Instant.now().plus(TTL)));
        totalCharacters += value.length();
        trimToBounds();
        return hash;
    }

    public synchronized String get(String hash) {
        cleanup();
        Entry entry = entries.get(hash == null ? "" : hash.trim());
        if (entry == null) return null;
        return entry.response();
    }

    private void cleanup() {
        Instant now = Instant.now();
        entries.entrySet().removeIf(item -> {
            if (!item.getValue().expiresAt().isAfter(now)) {
                totalCharacters -= item.getValue().response().length();
                return true;
            }
            return false;
        });
    }

    private void trimToBounds() {
        var iterator = entries.entrySet().iterator();
        while (entries.size() > MAX_RESULTS || totalCharacters > MAX_TOTAL_CHARACTERS) {
            if (!iterator.hasNext()) break;
            Entry removed = iterator.next().getValue();
            totalCharacters -= removed.response().length();
            iterator.remove();
        }
    }

    private String hash(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8));
            StringBuilder result = new StringBuilder(16);
            for (int index = 0; index < 8; index++) result.append(String.format("%02x", digest[index]));
            return result.toString();
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }

    private record Entry(String toolName, String response, Instant expiresAt) {
    }
}
