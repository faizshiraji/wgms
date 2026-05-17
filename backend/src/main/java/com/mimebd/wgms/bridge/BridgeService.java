package com.mimebd.wgms.bridge;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mimebd.wgms.config.BridgeProperties;
import com.mimebd.wgms.dto.BridgeRuntimeDto;
import com.mimebd.wgms.entity.Agent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class BridgeService {

    private final BridgeProperties properties;
    private final BridgeProcessManager processManager;
    private final BridgeHttpClient httpClient;
    private final ObjectMapper objectMapper;

    private volatile boolean lifecycleStartupComplete;

    public void requireManager(Agent agent) {
        if (agent == null || !"manager".equalsIgnoreCase(agent.getRole())) {
            throw new org.springframework.security.access.AccessDeniedException("Manager role required");
        }
    }

    public BridgeRuntimeDto getRuntime() {
        var dto = new BridgeRuntimeDto();
        dto.setEmbedded(properties.isEnabled());
        dto.setPort(properties.getPort());
        dto.setHttpBaseUrl(properties.httpBaseUrl());
        dto.setProcessRunning(processManager.isManagedProcessRunning());
        dto.setPid(processManager.getPid());
        dto.setPortInUse(processManager.isPortInUse());
        dto.setHttpReachable(processManager.isBridgeHttpReachable());
        dto.setStartedAt(processManager.getStartedAt());
        dto.setLastError(processManager.getLastError());
        try {
            dto.setLogFile(processManager.resolveLogFile().toString());
            dto.setWorkingDir(processManager.resolveWorkingDir().toString());
        } catch (Exception e) {
            dto.setLastError(e.getMessage());
        }
        return dto;
    }

    public ResponseEntity<String> proxyGet(String path) {
        return toJsonResponse(httpClient.get(path));
    }

    public ResponseEntity<String> proxyPost(String path) {
        return toJsonResponse(httpClient.post(path));
    }

    public void startProcess(Agent agent) {
        requireManager(agent);
        processManager.start();
        waitForHttpReady();
    }

    public void stopProcess(Agent agent) {
        requireManager(agent);
        processManager.stop();
    }

    public void restartProcess(Agent agent) {
        requireManager(agent);
        processManager.restart();
        waitForHttpReady();
    }

    @Scheduled(fixedDelayString = "${wgms.bridge.health-check-interval-ms:30000}")
    public void healthCheck() {
        if (!properties.isEnabled() || !properties.isAutoRestart() || !lifecycleStartupComplete) {
            return;
        }
        if (processManager.isWithinStartupGrace()) {
            return;
        }
        if (processManager.isBridgeHttpReachable()) {
            return;
        }
        if (processManager.isManagedProcessRunning()) {
            log.warn("Bridge HTTP unhealthy while process alive — restarting");
            try {
                processManager.restart();
                waitForHttpReady();
            } catch (Exception e) {
                log.error("Bridge auto-restart failed: {}", e.getMessage());
            }
            return;
        }
        if (properties.isAutoStart() && !processManager.isPortInUse()) {
            log.info("Bridge not reachable — auto-starting");
            try {
                processManager.start();
                waitForHttpReady();
            } catch (Exception e) {
                log.error("Bridge auto-start failed: {}", e.getMessage());
            }
        }
    }

    public void waitForHttpReadyPublic() {
        waitForHttpReady();
        lifecycleStartupComplete = true;
    }

    private void waitForHttpReady() {
        int attempts = Math.max(1, properties.getStartupTimeoutSec() / 2);
        for (int i = 0; i < attempts; i++) {
            if (processManager.isBridgeHttpReachable()) {
                return;
            }
            try {
                Thread.sleep(2000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
        }
        log.warn("Bridge did not respond within {}s", properties.getStartupTimeoutSec());
    }

    private ResponseEntity<String> toJsonResponse(ResponseEntity<String> upstream) {
        MediaType type = MediaType.APPLICATION_JSON;
        if (upstream.getHeaders().getContentType() != null) {
            type = upstream.getHeaders().getContentType();
        }
        return ResponseEntity.status(upstream.getStatusCode()).contentType(type).body(upstream.getBody());
    }

    public JsonNode fetchBridgeStatusJson() {
        ResponseEntity<String> resp = httpClient.get("/status");
        if (!resp.getStatusCode().is2xxSuccessful() || resp.getBody() == null) {
            return null;
        }
        try {
            return objectMapper.readTree(resp.getBody());
        } catch (Exception e) {
            return null;
        }
    }
}
