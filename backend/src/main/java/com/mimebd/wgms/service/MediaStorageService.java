package com.mimebd.wgms.service;

import com.mimebd.wgms.config.MediaProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

@Service
@RequiredArgsConstructor
public class MediaStorageService {

    private final MediaProperties properties;

    public Path resolveStorageDir() {
        Path configured = Paths.get(properties.getStorageDir());
        if (configured.isAbsolute()) {
            return configured.normalize();
        }
        Path cwd = Paths.get(System.getProperty("user.dir")).toAbsolutePath();
        for (Path base : List.of(cwd, cwd.resolve(".."))) {
            Path candidate = base.resolve(configured).normalize();
            if (Files.isDirectory(candidate) || Files.isDirectory(candidate.getParent())) {
                return candidate;
            }
        }
        return cwd.resolve(configured).normalize();
    }

    public Path resolveMediaFile(String storedAs) {
        if (storedAs == null || storedAs.isBlank()) {
            return null;
        }
        Path file = resolveStorageDir().resolve(storedAs).normalize();
        if (!file.startsWith(resolveStorageDir())) {
            return null;
        }
        return Files.isRegularFile(file) ? file : null;
    }

    public Resource loadAsResource(String storedAs) {
        Path file = resolveMediaFile(storedAs);
        return file != null ? new FileSystemResource(file) : null;
    }

    public MediaType guessMediaType(String mime, String mediaType) {
        if (mime != null && !mime.isBlank()) {
            try {
                return MediaType.parseMediaType(mime);
            } catch (Exception ignored) {
                // fall through
            }
        }
        if (mediaType == null) {
            return MediaType.APPLICATION_OCTET_STREAM;
        }
        return switch (mediaType.toLowerCase()) {
            case "image", "sticker" -> MediaType.IMAGE_JPEG;
            case "video", "ptv", "gif" -> MediaType.valueOf("video/mp4");
            case "audio", "ptt" -> MediaType.valueOf("audio/ogg");
            default -> MediaType.APPLICATION_OCTET_STREAM;
        };
    }
}
