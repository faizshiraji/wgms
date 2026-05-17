package com.mimebd.wgms.dto;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Data
public class SyncCompleteRequest {
    private List<GroupSyncUpdate> groups;

    @Data
    public static class GroupSyncUpdate {
        private String groupId;
        private LocalDateTime lastSyncedAt;
    }
}
