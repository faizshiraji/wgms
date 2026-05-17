package com.mimebd.wgms.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Data
@ConfigurationProperties(prefix = "wgms.media")
public class MediaProperties {
    /** Directory for WhatsApp media files (shared with bridge). */
    private String storageDir = ".run/media";
}
