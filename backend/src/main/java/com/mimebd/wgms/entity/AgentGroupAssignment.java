package com.mimebd.wgms.entity;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;

@Entity
@Table(name = "agent_group_assignments")
@Data
@NoArgsConstructor
@IdClass(AgentGroupAssignment.AgentGroupId.class)
public class AgentGroupAssignment {

    @Id
    @Column(name = "agent_id")
    private String agentId;

    @Id
    @Column(name = "group_id")
    private String groupId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "agent_id", insertable = false, updatable = false)
    private Agent agent;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "group_id", insertable = false, updatable = false)
    private Group group;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    public AgentGroupAssignment(String agentId, String groupId) {
        this.agentId = agentId;
        this.groupId = groupId;
    }

    @PrePersist
    public void prePersist() {
        if (createdAt == null) createdAt = LocalDateTime.now();
    }

    @Data
    @NoArgsConstructor
    public static class AgentGroupId implements Serializable {
        private String agentId;
        private String groupId;
    }
}
