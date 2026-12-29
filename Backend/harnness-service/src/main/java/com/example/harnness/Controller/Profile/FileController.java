package com.example.harnness.Controller.Profile;

import com.example.harnness.Files.FileDto;
import com.example.harnness.Files.FileStorageService;
import com.example.harnness.ProfileSettings.ProfileSettingsService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/users/{userId}/profile-settings/{labId}/files")
@RequiredArgsConstructor
public class FileController {

    private final FileStorageService fileStorageService;
    private final ProfileSettingsService profileSettingsService;

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public FileDto upload(
            @PathVariable Long userId, @PathVariable Long labId, @RequestPart("file") MultipartFile file) {
        profileSettingsService.findById(userId, labId);
        String base = "/users/" + userId + "/profile-settings/" + labId + "/files";
        return fileStorageService.store(userId, labId, file, base, fileStorageService.publicFileBaseUrl(userId, labId));
    }

    @GetMapping
    public List<FileDto> list(@PathVariable Long userId, @PathVariable Long labId) {
        profileSettingsService.findById(userId, labId);
        String base = "/users/" + userId + "/profile-settings/" + labId + "/files";
        return fileStorageService.list(userId, labId, base, fileStorageService.publicFileBaseUrl(userId, labId));
    }

    @GetMapping("/{name:.+}")
    public ResponseEntity<Resource> download(
            @PathVariable Long userId, @PathVariable Long labId, @PathVariable String name) {
        profileSettingsService.findById(userId, labId);
        Resource resource = fileStorageService.load(userId, labId, name);
        return ResponseEntity.ok()
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment()
                                .filename(resource.getFilename())
                                .build()
                                .toString())
                .contentType(MediaType.parseMediaType(fileStorageService.contentType(userId, labId, name)))
                .body(resource);
    }

    @DeleteMapping("/{name:.+}")
    public ResponseEntity<Void> delete(@PathVariable Long userId, @PathVariable Long labId, @PathVariable String name) {
        profileSettingsService.findById(userId, labId);
        fileStorageService.delete(userId, labId, name);
        return ResponseEntity.noContent().build();
    }
}
