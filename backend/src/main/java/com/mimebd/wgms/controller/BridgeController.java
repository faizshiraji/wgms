package com.mimebd.wgms.controller;

import com.fasterxml.jackson.databind.node.ObjectNode;
import com.mimebd.wgms.bridge.BridgeService;
import com.mimebd.wgms.dto.ApiResponse;
import com.mimebd.wgms.dto.BridgeRuntimeDto;
import com.mimebd.wgms.entity.Agent;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/bridge")
@RequiredArgsConstructor
public class BridgeController {

    private final BridgeService bridgeService;
    private final ObjectMapper objectMapper;

    @GetMapping("/runtime")
    public ResponseEntity<ApiResponse<BridgeRuntimeDto>> runtime(@AuthenticationPrincipal Agent user) {
        bridgeService.requireManager(user);
        return ResponseEntity.ok(ApiResponse.ok(bridgeService.getRuntime()));
    }

    @GetMapping("/status")
    public ResponseEntity<ApiResponse<ObjectNode>> combinedStatus(@AuthenticationPrincipal Agent user) {
        bridgeService.requireManager(user);
        BridgeRuntimeDto runtime = bridgeService.getRuntime();
        var root = JsonNodeFactory.instance.objectNode();
        root.set("runtime", objectMapper.valueToTree(runtime));
        var bridgeJson = bridgeService.fetchBridgeStatusJson();
        if (bridgeJson != null) {
            root.set("bridge", bridgeJson);
        }
        return ResponseEntity.ok(ApiResponse.ok(root));
    }

    @PostMapping("/start")
    public ResponseEntity<ApiResponse<BridgeRuntimeDto>> start(@AuthenticationPrincipal Agent user) {
        bridgeService.startProcess(user);
        return ResponseEntity.ok(ApiResponse.ok("Bridge started", bridgeService.getRuntime()));
    }

    @PostMapping("/stop")
    public ResponseEntity<ApiResponse<BridgeRuntimeDto>> stop(@AuthenticationPrincipal Agent user) {
        bridgeService.stopProcess(user);
        return ResponseEntity.ok(ApiResponse.ok("Bridge stopped", bridgeService.getRuntime()));
    }

    @PostMapping("/restart")
    public ResponseEntity<ApiResponse<BridgeRuntimeDto>> restart(@AuthenticationPrincipal Agent user) {
        bridgeService.restartProcess(user);
        return ResponseEntity.ok(ApiResponse.ok("Bridge restarted", bridgeService.getRuntime()));
    }

    /** Proxy: bridge GET /status */
    @GetMapping("/wa/status")
    public ResponseEntity<String> waStatus() {
        return bridgeService.proxyGet("/status");
    }

    /** Proxy: bridge GET /chats */
    @GetMapping("/wa/chats")
    public ResponseEntity<String> waChats() {
        return bridgeService.proxyGet("/chats");
    }

    /** Proxy: bridge POST /sync-now */
    @PostMapping("/wa/sync-now")
    public ResponseEntity<String> waSyncNow() {
        return bridgeService.proxyPost("/sync-now");
    }

    /** Proxy: bridge POST /disconnect */
    @PostMapping("/wa/disconnect")
    public ResponseEntity<String> waDisconnect() {
        return bridgeService.proxyPost("/disconnect");
    }
}
