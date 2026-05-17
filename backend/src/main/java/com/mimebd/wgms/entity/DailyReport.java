package com.mimebd.wgms.entity;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "daily_reports")
@Data
@NoArgsConstructor
public class DailyReport {
    @Id
    private String id;
    
    @Column(name = "report_date", nullable = false)
    private LocalDate reportDate;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "group_id")
    private Group group;
    
    @Column(name = "total_messages")
    private Integer totalMessages = 0;
    
    @Column(name = "total_tickets")
    private Integer totalTickets = 0;
    
    @Column(name = "resolved_tickets")
    private Integer resolvedTickets = 0;
    
    @Column(name = "escalated_tickets")
    private Integer escalatedTickets = 0;
    
    @Column(name = "avg_response_mins", precision = 5, scale = 2)
    private BigDecimal avgResponseMins = BigDecimal.ZERO;
    
    @Column(name = "report_json", columnDefinition = "JSON")
    private String reportJson;
    
    @Column(name = "generated_at")
    private LocalDateTime generatedAt;
    
    @PrePersist
    public void prePersist() {
        if (generatedAt == null) generatedAt = LocalDateTime.now();
        if (id == null) id = java.util.UUID.randomUUID().toString();
    }
}
