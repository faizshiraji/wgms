package com.mimebd.wgms.entity;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "message_analysis")
@Data
@NoArgsConstructor
public class MessageAnalysis {
    @Id
    private String id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "message_id", nullable = false, unique = true)
    private Message message;

    @Column(nullable = false, length = 40)
    private String intent;

    @Column(nullable = false)
    private Integer urgency = 1;

    @Column(name = "ticket_worthy_score", nullable = false, precision = 5, scale = 4)
    private BigDecimal ticketWorthyScore;

    @Column(name = "resolution_signal_score", nullable = false, precision = 5, scale = 4)
    private BigDecimal resolutionSignalScore;

    @Column(length = 20)
    private String sentiment;

    @Column(length = 50)
    private String category;

    @Column(name = "model_version", nullable = false, length = 20)
    private String modelVersion = "plan-a-v1";

    @Column(name = "decision_action", length = 40)
    private String decisionAction;

    @Column(name = "decision_reason", length = 500)
    private String decisionReason;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @PrePersist
    public void prePersist() {
        if (createdAt == null) createdAt = LocalDateTime.now();
        if (id == null) id = java.util.UUID.randomUUID().toString();
    }
}
