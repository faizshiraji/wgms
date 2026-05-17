package com.mimebd.wgms.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "wgms.nlp")
public class NlpProperties {
    private boolean enabled = true;
    private double ticketThreshold = 0.55;
    private double resolutionSuggestThreshold = 0.72;
    private double autoResolveThreshold = 0.88;
    private boolean autoResolveEnabled = false;
    private int threadWindowMinutes = 30;
    private int threadMaxMessages = 15;
    private int clientBurstCount = 2;
    private String modelVersion = "plan-a-v1";
}
