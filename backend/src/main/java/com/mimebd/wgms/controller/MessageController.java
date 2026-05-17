package com.mimebd.wgms.controller;

import com.mimebd.wgms.dto.ApiResponse;
import com.mimebd.wgms.entity.Message;
import com.mimebd.wgms.repository.MessageRepository;
import com.mimebd.wgms.service.MediaStorageService;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/messages")
@RequiredArgsConstructor
public class MessageController {
    private final MessageRepository messageRepository;
    private final MediaStorageService mediaStorageService;

    @PostMapping
    public ResponseEntity<ApiResponse<Message>> ingest(@RequestBody Message message) {
        if (message.getMessageHash() != null && messageRepository.existsByMessageHash(message.getMessageHash())) {
            return ResponseEntity.ok(ApiResponse.ok("Duplicate, skipped", null));
        }
        return ResponseEntity.ok(ApiResponse.ok(messageRepository.save(message)));
    }

    @GetMapping("/{id}/media")
    public ResponseEntity<Resource> getMedia(@PathVariable String id) {
        Message msg = messageRepository.findById(id).orElse(null);
        if (msg == null || !Boolean.TRUE.equals(msg.getHasMedia()) || msg.getMediaStoredAs() == null) {
            return ResponseEntity.notFound().build();
        }
        Resource resource = mediaStorageService.loadAsResource(msg.getMediaStoredAs());
        if (resource == null || !resource.exists()) {
            return ResponseEntity.notFound().build();
        }
        MediaType type = mediaStorageService.guessMediaType(msg.getMediaMime(), msg.getMediaType());
        String filename = msg.getMediaFilename() != null ? msg.getMediaFilename() : msg.getMediaStoredAs();
        return ResponseEntity.ok()
            .contentType(type)
            .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + filename.replace("\"", "") + "\"")
            .body(resource);
    }
}
