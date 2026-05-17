package com.mimebd.wgms.dto;

import lombok.Data;

import java.time.Instant;

@Data
public class BridgeRuntimeDto {
    private boolean embedded;
    private boolean processRunning;
    private boolean portInUse;
    private boolean httpReachable;
    private Long pid;
    private int port;
    private String httpBaseUrl;
    private String workingDir;
    private String logFile;
    private Instant startedAt;
    private String lastError;
}
