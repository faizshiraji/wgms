package com.mimebd.wgms.controller;

import com.mimebd.wgms.dto.*;
import com.mimebd.wgms.service.GroupConfigService;
import com.mimebd.wgms.service.MessageIngestService;
import com.mimebd.wgms.service.ReactionIngestService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/ingest")
@RequiredArgsConstructor
public class IngestController {

    private final MessageIngestService messageIngestService;
    private final ReactionIngestService reactionIngestService;
    private final GroupConfigService groupConfigService;

    @GetMapping("/monitored-groups")
    public ResponseEntity<ApiResponse<List<MonitoredGroupDto>>> monitoredGroups() {
        return ResponseEntity.ok(ApiResponse.ok(groupConfigService.listMonitoredForBridge()));
    }

    @PostMapping("/messages")
    public ResponseEntity<ApiResponse<IngestBatchResponse>> ingestMessages(@RequestBody IngestBatchRequest request) {
        var result = messageIngestService.ingestBatch(
            request.getMessages() != null ? request.getMessages() : List.of());
        return ResponseEntity.ok(ApiResponse.ok(result));
    }

    @PostMapping("/reactions")
    public ResponseEntity<ApiResponse<IngestReactionsResponse>> ingestReactions(
            @RequestBody IngestReactionsRequest request) {
        var result = reactionIngestService.ingestBatch(
            request.getReactions() != null ? request.getReactions() : List.of());
        return ResponseEntity.ok(ApiResponse.ok(result));
    }

    @PostMapping("/sync-complete")
    public ResponseEntity<ApiResponse<Void>> syncComplete(@RequestBody SyncCompleteRequest request) {
        groupConfigService.applySyncComplete(request);
        return ResponseEntity.ok(ApiResponse.ok(null));
    }
}
