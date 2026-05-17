package com.mimebd.wgms.bridge;

import com.mimebd.wgms.config.BridgeProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.ApplicationListener;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@Order(Ordered.LOWEST_PRECEDENCE)
@RequiredArgsConstructor
public class BridgeLifecycle implements ApplicationListener<ApplicationReadyEvent> {

    private final BridgeProperties properties;
    private final BridgeProcessManager processManager;
    private final BridgeService bridgeService;

    @Override
    public void onApplicationEvent(ApplicationReadyEvent event) {
        if (!properties.isEnabled() || !properties.isAutoStart()) {
            log.info("WhatsApp bridge auto-start skipped (enabled={}, autoStart={})",
                properties.isEnabled(), properties.isAutoStart());
            return;
        }
        try {
            log.info("Auto-starting embedded WhatsApp bridge on port {}…", properties.getPort());
            processManager.start();
            bridgeService.waitForHttpReadyPublic();
        } catch (Exception e) {
            log.error("Could not auto-start WhatsApp bridge: {} — use POST /api/bridge/restart", e.getMessage());
        }
    }
}
