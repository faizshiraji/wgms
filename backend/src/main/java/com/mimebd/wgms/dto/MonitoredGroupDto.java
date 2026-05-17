package com.mimebd.wgms.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@AllArgsConstructor
public class MonitoredGroupDto {
    private String id;
    private String name;
    private String waGroupId;
    private LocalDateTime lastSyncedAt;
}
