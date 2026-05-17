package com.mimebd.wgms.controller;

import com.mimebd.wgms.dto.*;
import com.mimebd.wgms.entity.Agent;
import com.mimebd.wgms.service.PhonebookService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/phonebook")
@RequiredArgsConstructor
public class PhonebookController {

    private final PhonebookService phonebookService;

    @GetMapping
    public ResponseEntity<ApiResponse<List<PhonebookContactDto>>> list(
            @RequestParam(required = false) String type) {
        return ResponseEntity.ok(ApiResponse.ok(phonebookService.listAll(type)));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<PhonebookContactDto>> get(@PathVariable String id) {
        return ResponseEntity.ok(ApiResponse.ok(phonebookService.getById(id)));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<PhonebookContactDto>> create(
            @AuthenticationPrincipal Agent user,
            @RequestBody PhonebookUpsertRequest request) {
        phonebookService.requireManager(user);
        return ResponseEntity.ok(ApiResponse.ok(phonebookService.create(request)));
    }

    @PatchMapping("/{id}")
    public ResponseEntity<ApiResponse<PhonebookContactDto>> update(
            @AuthenticationPrincipal Agent user,
            @PathVariable String id,
            @RequestBody PhonebookUpsertRequest request) {
        phonebookService.requireManager(user);
        return ResponseEntity.ok(ApiResponse.ok(phonebookService.update(id, request)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(
            @AuthenticationPrincipal Agent user,
            @PathVariable String id) {
        phonebookService.requireManager(user);
        phonebookService.delete(id);
        return ResponseEntity.ok(ApiResponse.ok(null));
    }

    @PostMapping("/discover")
    public ResponseEntity<ApiResponse<PhonebookDiscoverResult>> discover(
            @AuthenticationPrincipal Agent user) {
        phonebookService.requireManager(user);
        return ResponseEntity.ok(ApiResponse.ok(phonebookService.discoverFromMessages()));
    }

    @PostMapping("/sync-agents")
    public ResponseEntity<ApiResponse<Map<String, Integer>>> syncAgents(
            @AuthenticationPrincipal Agent user) {
        phonebookService.requireManager(user);
        int count = phonebookService.syncAllAgentsToPhonebook();
        return ResponseEntity.ok(ApiResponse.ok(Map.of("synced", count)));
    }

    @PostMapping("/relabel-tickets")
    public ResponseEntity<ApiResponse<Map<String, Integer>>> relabelTickets(
            @AuthenticationPrincipal Agent user) {
        phonebookService.requireManager(user);
        int count = phonebookService.relabelTicketsFromSourceMessages();
        return ResponseEntity.ok(ApiResponse.ok(Map.of("updated", count)));
    }
}
