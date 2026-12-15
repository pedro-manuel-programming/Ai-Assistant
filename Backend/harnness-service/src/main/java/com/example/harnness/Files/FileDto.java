package com.example.harnness.Files;

public record FileDto(String name, long size, String contentType, String uploaderUrl, String downloaderUrl) {
}
