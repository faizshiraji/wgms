package com.mimebd.wgms.controller;

import com.mimebd.wgms.dto.*;
import com.mimebd.wgms.entity.Group;
import com.mimebd.wgms.service.GroupConfigService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/groups")
@RequiredArgsConstructor
public class GroupController {
    private final GroupConfigService groupConfigService;
    
    @GetMapping
    public ResponseEntity<?> listGroups(
            @RequestParam(required = false, defaultValue = "false") boolean configured) {
        groupConfigService.sanitizeMonitoringFlags();
        if (configured) {
            return ResponseEntity.ok(ApiResponse.ok(groupConfigService.listConfiguredCards()));
        }
        return ResponseEntity.ok(ApiResponse.ok(groupConfigService.listActive()));
    }

    @GetMapping("/all")
    public ResponseEntity<ApiResponse<List<Group>>> getAll() {
        return ResponseEntity.ok(ApiResponse.ok(groupConfigService.listAll()));
    }
    
    @GetMapping("/{id}/messages")
    public ResponseEntity<ApiResponse<Page<MessageDto>>> getMessages(
            @PathVariable String id,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        Page<MessageDto> messages = groupConfigService.getGroupMessages(id, PageRequest.of(page, size));
        return ResponseEntity.ok(ApiResponse.ok(messages));
    }
    
    @PostMapping
    public ResponseEntity<ApiResponse<Group>> create(@RequestBody GroupCreateRequest request) {
        try {
            return ResponseEntity.ok(ApiResponse.ok(groupConfigService.create(request)));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        }
    }

    @PatchMapping("/{id}")
    public ResponseEntity<ApiResponse<Group>> update(@PathVariable String id, @RequestBody GroupUpdateRequest request) {
        try {
            return ResponseEntity.ok(ApiResponse.ok(groupConfigService.update(id, request)));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        }
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable String id) {
        try {
            groupConfigService.delete(id);
            return ResponseEntity.ok(ApiResponse.ok(null));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(ApiResponse.error(e.getMessage()));
        }
    }
}
