package com.mimebd.wgms.dto;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Data
public class GroupCardDto {
    private String id;
    private String name;
    private String waGroupId;
    private String waGroupName;
    private Boolean monitorEnabled;
    private Boolean isActive;
    private LocalDateTime lastSyncedAt;
    private LocalDateTime createdAt;
    private long messageCount;
    private long openTicketCount;
    private List<WatchNumberDto> watchNumbers;
}
