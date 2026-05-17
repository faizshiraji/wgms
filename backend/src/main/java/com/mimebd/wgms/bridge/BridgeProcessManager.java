package com.mimebd.wgms.bridge;

import com.mimebd.wgms.config.BridgeProperties;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import jakarta.annotation.PreDestroy;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

@Slf4j
@Component
@RequiredArgsConstructor
public class BridgeProcessManager {

    private final BridgeProperties properties;

    @Value("${wgms.ingest.api-key:wgms-ingest-dev-key}")
    private String ingestApiKey;

    private final AtomicReference<Process> processRef = new AtomicReference<>();
    @Getter
    private volatile Instant startedAt;
    @Getter
    private volatile String lastError;
    private volatile long lastStartEpochMs;

    public synchronized boolean isManagedProcessRunning() {
        Process p = processRef.get();
        return p != null && p.isAlive();
    }

    public Long getPid() {
        Process p = processRef.get();
        if (p == null || !p.isAlive()) {
            return null;
        }
        return p.pid();
    }

    public Path resolveWorkingDir() {
        if (properties.getWorkingDir() != null && !properties.getWorkingDir().isBlank()) {
            return Path.of(properties.getWorkingDir()).toAbsolutePath().normalize();
        }
        Path cwd = Path.of(System.getProperty("user.dir")).toAbsolutePath();
        Path inCwd = cwd.resolve("whatsapp-bridge");
        if (Files.isDirectory(inCwd.resolve("src"))) {
            return inCwd;
        }
        Path parent = cwd.resolve("../whatsapp-bridge").normalize();
        if (Files.isDirectory(parent.resolve("src"))) {
            return parent;
        }
        throw new IllegalStateException(
            "whatsapp-bridge not found. Set wgms.bridge.working-dir or run from the repo root.");
    }

    public Path resolveLogFile() {
        Path log = Path.of(properties.getLogFile());
        if (log.isAbsolute()) {
            return log;
        }
        Path root = resolveWorkingDir().getParent();
        if (root == null) {
            root = Path.of(System.getProperty("user.dir"));
        }
        return root.resolve(log).normalize();
    }

    public synchronized void start() {
        if (!properties.isEnabled()) {
            log.info("Bridge embedded process disabled (wgms.bridge.enabled=false)");
            return;
        }
        if (isManagedProcessRunning()) {
            log.info("Bridge process already running (pid {})", getPid());
            return;
        }
        if (isPortInUse()) {
            log.warn("Port {} already in use — assuming external bridge", properties.getPort());
            lastError = null;
            return;
        }

        lastStartEpochMs = System.currentTimeMillis();

        Path workDir = resolveWorkingDir();
        Path logFile = resolveLogFile();
        try {
            Files.createDirectories(logFile.getParent());
        } catch (Exception e) {
            throw new IllegalStateException("Cannot create log directory: " + e.getMessage(), e);
        }

        Path repoRoot = workDir.getParent() != null ? workDir.getParent() : workDir;
        Path mediaDir = repoRoot.resolve(".run").resolve("media");
        try {
            Files.createDirectories(mediaDir);
        } catch (Exception e) {
            log.warn("Could not create media directory {}: {}", mediaDir, e.getMessage());
        }

        if (!Files.isDirectory(workDir.resolve("node_modules"))) {
            lastError = "Run npm install in " + workDir;
            throw new IllegalStateException(lastError);
        }

        List<String> cmd = List.of(
            properties.getNodeExecutable(),
            "src/index.js"
        );

        ProcessBuilder pb = new ProcessBuilder(cmd);
        pb.directory(workDir.toFile());
        pb.redirectOutput(ProcessBuilder.Redirect.appendTo(logFile.toFile()));
        pb.redirectError(ProcessBuilder.Redirect.appendTo(logFile.toFile()));

        var env = pb.environment();
        env.put("BRIDGE_PORT", String.valueOf(properties.getPort()));
        env.put("BACKEND_URL", properties.getBackendUrl());
        env.put("INGEST_API_KEY", ingestApiKey);
        env.put("SYNC_INTERVAL_SEC", String.valueOf(properties.getSyncIntervalSec()));
        env.put("MEDIA_DIR", mediaDir.toAbsolutePath().toString());
        if (properties.getChromePath() != null && !properties.getChromePath().isBlank()) {
            env.put("CHROME_PATH", properties.getChromePath());
        }

        try {
            Process process = pb.start();
            processRef.set(process);
            startedAt = Instant.now();
            lastError = null;
            log.info("Started WhatsApp bridge pid={} dir={} port={}", process.pid(), workDir, properties.getPort());
        } catch (Exception e) {
            lastError = e.getMessage();
            throw new IllegalStateException("Failed to start bridge: " + e.getMessage(), e);
        }
    }

    public synchronized void stop() {
        Process p = processRef.getAndSet(null);
        if (p != null && p.isAlive()) {
            log.info("Stopping bridge process pid={}", p.pid());
            p.destroy();
            try {
                if (!p.waitFor(8, TimeUnit.SECONDS)) {
                    p.destroyForcibly();
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                p.destroyForcibly();
            }
        }
        killListeningPortProcesses(properties.getPort());
        startedAt = null;
    }

    public synchronized void restart() {
        stop();
        try {
            Thread.sleep(1500);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        start();
    }

    public boolean isPortListening() {
        return !findListeningPortPids(properties.getPort()).isEmpty();
    }

    /** @deprecated use {@link #isPortListening()} */
    public boolean isPortInUse() {
        return isPortListening();
    }

    public boolean isWithinStartupGrace() {
        if (lastStartEpochMs == 0) {
            return false;
        }
        long graceMs = properties.getStartupTimeoutSec() * 1000L;
        return System.currentTimeMillis() - lastStartEpochMs < graceMs;
    }

    public boolean isBridgeHttpReachable() {
        try {
            var conn = java.net.URI.create(properties.httpBaseUrl() + "/status").toURL().openConnection();
            conn.setConnectTimeout(2000);
            conn.setReadTimeout(2000);
            conn.connect();
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    @PreDestroy
    public void onShutdown() {
        if (properties.isEnabled()) {
            stop();
        }
    }

    private void killListeningPortProcesses(int port) {
        for (long pid : findListeningPortPids(port)) {
            try {
                ProcessHandle.of(pid).ifPresent(ph -> {
                    log.info("Killing process on port {}: pid={}", port, pid);
                    ph.destroy();
                    ph.onExit().orTimeout(5, TimeUnit.SECONDS).join();
                });
            } catch (Exception e) {
                log.warn("Could not kill pid {}: {}", pid, e.getMessage());
            }
        }
    }

    private List<Long> findListeningPortPids(int port) {
        List<Long> pids = new ArrayList<>();
        try {
            Process proc = new ProcessBuilder("lsof", "-tiTCP:" + port, "-sTCP:LISTEN").start();
            try (var reader = new BufferedReader(new InputStreamReader(proc.getInputStream()))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    line = line.trim();
                    if (!line.isEmpty()) {
                        pids.add(Long.parseLong(line));
                    }
                }
            }
            proc.waitFor(3, TimeUnit.SECONDS);
        } catch (Exception e) {
            log.debug("lsof unavailable: {}", e.getMessage());
        }
        return pids;
    }
}
