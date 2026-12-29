package com.example.harnness.Files;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Objects;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Service
public class FileStorageService {

    private final String storageRoot;
    private final String publicUrl;

    public FileStorageService(
            @Value("${harnness.files.root:./storage/files}") String storageRoot,
            @Value("${harnness.public-url:http://localhost:8080}") String publicUrl) {
        this.storageRoot = storageRoot;
        this.publicUrl = publicUrl.replaceAll("/$", "");
    }

    public FileDto store(Long userId, Long labId, MultipartFile file, String uploaderUrl, String downloaderBaseUrl) {
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A non-empty file is required");
        }

        String name = cleanName(file.getOriginalFilename());
        Path target = resolve(userId, labId, name);
        try {
            Files.createDirectories(target.getParent());
            try (InputStream input = file.getInputStream()) {
                Files.copy(input, target, StandardCopyOption.REPLACE_EXISTING);
            }
            return new FileDto(
                    name,
                    Files.size(target),
                    normalizeContentType(file.getContentType()),
                    uploaderUrl,
                    downloaderBaseUrl + "/" + encodePath(name));
        } catch (IOException exception) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Unable to store file", exception);
        }
    }

    public List<FileDto> list(Long userId, Long labId, String uploaderUrl, String downloaderBaseUrl) {
        Path directory = directory(userId, labId);
        try {
            if (!Files.exists(directory)) return List.of();
            try (var files = Files.list(directory)) {
                return files.filter(Files::isRegularFile)
                        .map(path -> describe(path, uploaderUrl, downloaderBaseUrl))
                        .toList();
            }
        } catch (IOException exception) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Unable to list files", exception);
        }
    }

    public Resource load(Long userId, Long labId, String name) {
        Path path = resolve(userId, labId, cleanName(name));
        try {
            Resource resource = new UrlResource(path.toUri());
            if (!resource.exists() || !resource.isReadable()) throw notFound(name);
            return resource;
        } catch (IOException exception) {
            throw notFound(name);
        }
    }

    public String contentType(Long userId, Long labId, String name) {
        try {
            String detected = Files.probeContentType(resolve(userId, labId, cleanName(name)));
            return detected == null ? "application/octet-stream" : detected;
        } catch (IOException exception) {
            return "application/octet-stream";
        }
    }

    public FileDto storeGenerated(Long userId, Long labId, String name, String contentType, byte[] data) {
        String cleanName = cleanName(name);
        Path target = resolve(userId, labId, cleanName);
        try {
            Files.createDirectories(target.getParent());
            Files.write(target, data);
            String base = "/users/" + userId + "/profile-settings/" + labId + "/files";
            return new FileDto(
                    cleanName,
                    data.length,
                    normalizeContentType(contentType),
                    base,
                    publicUrl + base + "/" + encodePath(cleanName));
        } catch (IOException exception) {
            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR, "Unable to store generated file", exception);
        }
    }

    public String publicFileBaseUrl(Long userId, Long labId) {
        return publicUrl + "/users/" + userId + "/profile-settings/" + labId + "/files";
    }

    public String toPublicUrl(String path) {
        if (path == null || path.isBlank() || path.startsWith("http://") || path.startsWith("https://")) {
            return path;
        }
        return path.startsWith("/") ? publicUrl + path : path;
    }

    private String normalizeContentType(String contentType) {
        return StringUtils.hasText(contentType) ? contentType : "application/octet-stream";
    }

    public void delete(Long userId, Long labId, String name) {
        try {
            if (!Files.deleteIfExists(resolve(userId, labId, cleanName(name)))) throw notFound(name);
        } catch (IOException exception) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Unable to delete file", exception);
        }
    }

    private FileDto describe(Path path, String uploaderUrl, String downloaderBaseUrl) {
        try {
            return new FileDto(
                    path.getFileName().toString(),
                    Files.size(path),
                    Files.probeContentType(path) == null ? "application/octet-stream" : Files.probeContentType(path),
                    uploaderUrl,
                    downloaderBaseUrl + "/" + encodePath(path.getFileName().toString()));
        } catch (IOException exception) {
            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR, "Unable to read file metadata", exception);
        }
    }

    private Path directory(Long userId, Long labId) {
        return Path.of(storageRoot)
                .toAbsolutePath()
                .normalize()
                .resolve(userId.toString())
                .resolve(labId.toString());
    }

    private Path resolve(Long userId, Long labId, String name) {
        Path directory = directory(userId, labId);
        Path path = directory.resolve(name).normalize();
        if (!path.startsWith(directory)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid file name");
        return path;
    }

    private String cleanName(String name) {
        String cleaned = StringUtils.cleanPath(Objects.requireNonNullElse(name, ""));
        if (!StringUtils.hasText(cleaned) || cleaned.contains("..") || cleaned.contains("/")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid file name");
        }
        return cleaned;
    }

    private String encodePath(String name) {
        return java.net.URLEncoder.encode(name, java.nio.charset.StandardCharsets.UTF_8)
                .replace("+", "%20");
    }

    private ResponseStatusException notFound(String name) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "File not found: " + name);
    }
}
