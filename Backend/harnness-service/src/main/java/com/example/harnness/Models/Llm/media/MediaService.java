package com.example.harnness.Models.Llm.media;

import com.example.harnness.Files.FileDto;
import com.example.harnness.Files.FileStorageService;
import com.example.harnness.Models.Llm.Contracts.LlmMediaDto;
import com.example.harnness.Models.Llm.Contracts.LlmResponse;
import com.example.harnness.Models.Llm.capabilities.ModelCapabilityService;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.content.Media;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

/** Resolves user-owned attachments for inference and stores generated media in the same profile. */
@Service
@RequiredArgsConstructor
public class MediaService {

    private final ModelCapabilityService modelCapabilityService;
    private final FileStorageService fileStorageService;

    public List<Media> prepareMedia(
            String path,
            String model,
            Long userId,
            Long profileSettingsId,
            List<String> inputMediaUrls,
            List<MultipartFile> files) {
        List<Media> requestMedia = new ArrayList<>(resolveReferencedMedia(
                path,
                model,
                userId,
                profileSettingsId,
                inputMediaReferences(userId, profileSettingsId, inputMediaUrls)));
        requestMedia.addAll(convertUploadedFiles(files));
        return requestMedia;
    }

    private List<Media> convertUploadedFiles(List<MultipartFile> files) {
        List<Media> media = new ArrayList<>();
        for (MultipartFile file : files) {
            try {
                String contentType = file.getContentType();
                if (contentType == null || contentType.isBlank()) {
                    throw new IllegalArgumentException("Attachment content type is missing");
                }
                ByteArrayResource resource = new ByteArrayResource(file.getBytes()) {
                    @Override
                    public String getFilename() {
                        return file.getOriginalFilename();
                    }
                };
                media.add(new Media(MediaType.parseMediaType(contentType), resource));
            } catch (Exception exception) {
                throw new IllegalArgumentException("Unable to read attachment", exception);
            }
        }
        return media;
    }

    private List<Media> resolveReferencedMedia(
            String path, String model, Long userId, Long profileSettingsId, List<LlmMediaDto> references) {
        List<Media> media = new ArrayList<>();
        for (LlmMediaDto reference : references) {
            if (reference.getUrl() == null || reference.getUrl().isBlank()) continue;
            String modality = contextModality(reference.getMediaType());
            if (!modelCapabilityService.supportsInput(path, model, modality, userId)) continue;
            try {
                MediaType mediaType = MediaType.parseMediaType(reference.getMediaType());
                if (isLocalFileUrl(reference.getUrl(), userId, profileSettingsId)) {
                    String name = URLDecoder.decode(
                            URI.create(reference.getUrl())
                                    .getPath()
                                    .substring(URI.create(reference.getUrl())
                                                    .getPath()
                                                    .lastIndexOf('/')
                                            + 1),
                            StandardCharsets.UTF_8);
                    var resource = fileStorageService.load(userId, profileSettingsId, name);
                    byte[] bytes = resource.getInputStream().readAllBytes();
                    media.add(new Media(mediaType, new ByteArrayResource(bytes) {
                        @Override
                        public String getFilename() {
                            return reference.getName();
                        }
                    }));
                } else {
                    media.add(new Media(mediaType, URI.create(reference.getUrl())));
                }
            } catch (Exception exception) {
                // A stale attachment should not prevent the current request from completing.
            }
        }
        return media;
    }

    private List<LlmMediaDto> inputMediaReferences(Long userId, Long profileSettingsId, List<String> urls) {
        if (urls == null || urls.isEmpty()) return List.of();
        return urls.stream()
                .filter(url -> url != null && !url.isBlank())
                .map(url -> new LlmMediaDto(localMediaContentType(userId, profileSettingsId, url), null, url, url))
                .toList();
    }

    private String localMediaContentType(Long userId, Long profileSettingsId, String url) {
        if (isLocalFileUrl(url, userId, profileSettingsId)) {
            String name = URLDecoder.decode(
                    URI.create(url)
                            .getPath()
                            .substring(URI.create(url).getPath().lastIndexOf('/') + 1),
                    StandardCharsets.UTF_8);
            return fileStorageService.contentType(userId, profileSettingsId, name);
        }
        return "image/jpeg";
    }

    private boolean isLocalFileUrl(String url, Long userId, Long profileSettingsId) {
        return url.contains("/users/" + userId + "/profile-settings/" + profileSettingsId + "/files/");
    }

    private String contextModality(String mediaType) {
        if (mediaType == null) return "file";
        String normalized = mediaType.toLowerCase(Locale.ROOT);
        if (normalized.startsWith("image/")) return "image";
        if (normalized.startsWith("audio/")) return "audio";
        if (normalized.startsWith("video/")) return "video";
        return "file";
    }

    public String resolveFileModality(MultipartFile file) {
        return contextModality(file.getContentType());
    }

    public LlmResponse persistMedia(LlmResponse response, Long userId, Long profileSettingsId) {
        if (userId == null
                || profileSettingsId == null
                || response.getMedia() == null
                || response.getMedia().isEmpty()) return response;

        List<LlmMediaDto> stored = response.getMedia().stream()
                .map(media -> persistMedia(media, userId, profileSettingsId))
                .toList();
        response.setMedia(stored);
        return response;
    }

    private LlmMediaDto persistMedia(LlmMediaDto media, Long userId, Long profileSettingsId) {
        if (media.getData() == null || !media.getData().startsWith("data:")) return media;
        int separator = media.getData().indexOf(',');
        if (separator < 0) return media;
        String header = media.getData().substring(5, separator);
        String contentType = header.split(";", 2)[0];
        try {
            byte[] bytes = Base64.getDecoder().decode(media.getData().substring(separator + 1));
            String extension =
                    contentType.substring(contentType.indexOf('/') + 1).replaceAll("[^a-zA-Z0-9]", "");
            String name = (media.getName() == null ? "generated-file" : media.getName()) + "-"
                    + UUID.randomUUID().toString().substring(0, 8) + "." + extension;
            FileDto file = fileStorageService.storeGenerated(userId, profileSettingsId, name, contentType, bytes);
            return new LlmMediaDto(contentType, null, file.downloaderUrl(), file.name());
        } catch (IllegalArgumentException exception) {
            throw new IllegalStateException("Unable to persist generated media", exception);
        }
    }
}
