package com.mimebd.wgms.entity;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import java.time.LocalDateTime;

@Entity
@Table(name = "groups_tbl")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Group {
    @Id
    private String id;
    
    @Column(nullable = false, length = 100)
    private String name;
    
    @Column(name = "wa_group_id", unique = true, length = 100)
    private String waGroupId;
    
    @Column(name = "created_at")
    private LocalDateTime createdAt;
    
    @Column(name = "is_active")
    private Boolean isActive = true;

    @Column(name = "monitor_enabled")
    private Boolean monitorEnabled = false;

    @Column(name = "last_synced_at")
    private LocalDateTime lastSyncedAt;
    
    @PrePersist
    public void prePersist() {
        if (createdAt == null) createdAt = LocalDateTime.now();
        if (id == null) id = java.util.UUID.randomUUID().toString();
    }
}
