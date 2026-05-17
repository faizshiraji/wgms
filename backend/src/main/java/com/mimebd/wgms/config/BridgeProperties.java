package com.mimebd.wgms.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Data
@ConfigurationProperties(prefix = "wgms.bridge")
public class BridgeProperties {

    /** Spawn and manage the Node bridge process from this JVM. */
    private boolean enabled = true;

    /** Start the bridge when Spring Boot is ready. */
    private boolean autoStart = true;

    /** Restart the bridge if the process or HTTP health check fails. */
    private boolean autoRestart = true;

    /** Path to whatsapp-bridge/ (empty = auto-detect from working directory). */
    private String workingDir = "";

    private String nodeExecutable = "node";

    private int port = 3001;

    /** BACKEND_URL passed to the bridge child process. */
    private String backendUrl = "http://localhost:8080";

    /** When enabled=false, HTTP client uses this URL instead of spawning a child. */
    private String externalBaseUrl = "";

    private int syncIntervalSec = 120;

    private String chromePath = "";

    /** Relative to repo root or absolute. */
    private String logFile = ".run/bridge.log";

    private int startupTimeoutSec = 120;

    private int healthCheckIntervalSec = 30;

    public String httpBaseUrl() {
        if (!enabled && externalBaseUrl != null && !externalBaseUrl.isBlank()) {
            return externalBaseUrl.replaceAll("/$", "");
        }
        return "http://127.0.0.1:" + port;
    }
}
