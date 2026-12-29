package com.example.harnness.Tools.Mcp;

public final class McpToolNameParser {

    private static final String SEPARATOR = "__";

    private McpToolNameParser() {}

    public static String providerSafe(String value) {
        String safe = value == null ? "" : value.replaceAll("[^A-Za-z0-9_-]", "_");
        return safe.length() > 64 ? safe.substring(0, 64) : safe;
    }

    public static Parts split(String qualifiedName) {
        if (qualifiedName == null || qualifiedName.isBlank()) {
            throw new IllegalArgumentException("Tool name cannot be null or blank");
        }

        int separatorIndex = qualifiedName.indexOf(SEPARATOR);
        if (separatorIndex <= 0 || separatorIndex + SEPARATOR.length() >= qualifiedName.length()) {
            throw new IllegalArgumentException("Tool name must use the format <mcpName>__<toolName>: " + qualifiedName);
        }

        return new Parts(
                qualifiedName.substring(0, separatorIndex),
                qualifiedName.substring(separatorIndex + SEPARATOR.length()));
    }

    public record Parts(String mcpName, String toolName) {}
}
