package com.mimebd.wgms.entity;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "message_reactions")
@Data
@NoArgsConstructor
public class MessageReaction {
    @Id
    private String id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "message_id", nullable = false)
    private Message message;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "group_id", nullable = false)
    private Group group;

    @Column(name = "parent_message_hash", nullable = false, length = 64)
    private String parentMessageHash;

    @Column(name = "reaction_hash", nullable = false, unique = true, length = 64)
    private String reactionHash;

    @Column(name = "reactor_raw", nullable = false, length = 100)
    private String reactorRaw;

    @Column(nullable = false, length = 32)
    private String emoji;

    @Column(name = "reacted_at", nullable = false)
    private LocalDateTime reactedAt;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @PrePersist
    public void prePersist() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
        if (id == null) {
            id = java.util.UUID.randomUUID().toString();
        }
    }
}
