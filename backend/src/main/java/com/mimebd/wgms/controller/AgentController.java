package com.mimebd.wgms.controller;

import com.mimebd.wgms.dto.*;
import com.mimebd.wgms.entity.Agent;
import com.mimebd.wgms.service.AgentService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/agents")
@RequiredArgsConstructor
public class AgentController {

    private final AgentService agentService;

    @GetMapping
    public ResponseEntity<ApiResponse<AgentsOverviewDto>> getOverview() {
        return ResponseEntity.ok(ApiResponse.ok(agentService.getOverview()));
    }

    @GetMapping("/leaderboard")
    public ResponseEntity<ApiResponse<List<AgentLeaderboardDto>>> getLeaderboard() {
        return ResponseEntity.ok(ApiResponse.ok(agentService.getLeaderboard()));
    }

    @GetMapping("/form-options")
    public ResponseEntity<ApiResponse<AgentFormOptionsDto>> getFormOptions() {
        return ResponseEntity.ok(ApiResponse.ok(agentService.getFormOptions()));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<AgentCardDto>> createAgent(
            @AuthenticationPrincipal Agent currentUser,
            @RequestBody CreateAgentRequest request) {
        return ResponseEntity.ok(ApiResponse.ok(agentService.createAgent(request, currentUser)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteAgent(
            @AuthenticationPrincipal Agent currentUser,
            @PathVariable String id) {
        agentService.deleteAgent(id, currentUser);
        return ResponseEntity.ok(ApiResponse.ok(null));
    }

    @PostMapping("/{id}/relink-messages")
    public ResponseEntity<ApiResponse<AgentCardDto>> relinkMessages(
            @AuthenticationPrincipal Agent currentUser,
            @PathVariable String id) {
        return ResponseEntity.ok(ApiResponse.ok(agentService.relinkMessages(id, currentUser)));
    }

    @GetMapping("/{id}/messages")
    public ResponseEntity<ApiResponse<Page<MessageDto>>> getMessages(
            @PathVariable String id,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "100") int size) {
        return ResponseEntity.ok(ApiResponse.ok(agentService.getAgentMessages(id, page, size)));
    }
}
