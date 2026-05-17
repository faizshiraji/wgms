package com.mimebd.wgms.controller;

import com.mimebd.wgms.dto.AnalysisFeedbackRequest;
import com.mimebd.wgms.dto.ApiResponse;
import com.mimebd.wgms.dto.TicketUpdateRequest;
import com.mimebd.wgms.entity.AnalysisFeedback;
import com.mimebd.wgms.dto.TicketDto;
import com.mimebd.wgms.service.AnalysisFeedbackService;
import com.mimebd.wgms.service.TicketService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/tickets")
@RequiredArgsConstructor
public class TicketController {
    private final TicketService ticketService;
    private final AnalysisFeedbackService analysisFeedbackService;
    
    @GetMapping
    public ResponseEntity<ApiResponse<Page<TicketDto>>> getAll(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String groupId,
            @RequestParam(required = false) String agentId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        Page<TicketDto> tickets = ticketService.getAll(status, groupId, agentId,
            PageRequest.of(page, size, Sort.by("createdAt").descending()));
        return ResponseEntity.ok(ApiResponse.ok(tickets));
    }
    
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<TicketDto>> getById(@PathVariable String id) {
        return ResponseEntity.ok(ApiResponse.ok(ticketService.getById(id)));
    }
    
    @PatchMapping("/{id}")
    public ResponseEntity<ApiResponse<TicketDto>> update(
            @PathVariable String id,
            @RequestBody TicketUpdateRequest request) {
        return ResponseEntity.ok(ApiResponse.ok(ticketService.update(id, request)));
    }

    @PostMapping("/{id}/nlp-feedback")
    public ResponseEntity<ApiResponse<AnalysisFeedback>> nlpFeedback(
            @PathVariable String id,
            @RequestBody AnalysisFeedbackRequest request) {
        return ResponseEntity.ok(ApiResponse.ok(analysisFeedbackService.submitForTicket(id, request)));
    }
}
