package com.mimebd.wgms.entity;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;

@Entity
@Table(name = "tickets")
@Data
@NoArgsConstructor
public class Ticket {
    @Id
    private String id;
    
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "group_id")
    private Group group;
    
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assigned_agent_id")
    private Agent assignedAgent;
    
    @Column(name = "client_identifier", nullable = false, length = 100)
    private String clientIdentifier;
    
    @Column(nullable = false, length = 20)
    private String status = "OPEN";
    
    @Column(nullable = false, length = 10)
    private String priority = "MEDIUM";
    
    @Column(length = 50)
    private String category;
    
    @Column(name = "conversation_excerpt", columnDefinition = "TEXT")
    private String conversationExcerpt;
    
    @Column(name = "response_time_mins")
    private Integer responseTimeMins;
    
    @Column(name = "created_at")
    private LocalDateTime createdAt;
    
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
    
    @Column(name = "resolved_at")
    private LocalDateTime resolvedAt;

    @Column(name = "suggest_resolve", nullable = false)
    private Boolean suggestResolve = false;

    @Column(name = "resolution_confidence", precision = 5, scale = 4)
    private java.math.BigDecimal resolutionConfidence;

    @Column(name = "auto_resolved", nullable = false)
    private Boolean autoResolved = false;

    @Column(name = "resolution_reason", length = 500)
    private String resolutionReason;

    @Column(name = "source_message_id", length = 36)
    private String sourceMessageId;
    
    @PrePersist
    public void prePersist() {
        if (createdAt == null) createdAt = LocalDateTime.now();
        if (updatedAt == null) updatedAt = LocalDateTime.now();
        if (id == null) id = java.util.UUID.randomUUID().toString();
    }
    
    @PreUpdate
    public void preUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
