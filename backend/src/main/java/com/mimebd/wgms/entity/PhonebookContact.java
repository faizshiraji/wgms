package com.mimebd.wgms.entity;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;

@Entity
@Table(name = "phonebook_contacts")
@Data
@NoArgsConstructor
public class PhonebookContact {

    @Id
    private String id;

    @Column(name = "phone_number", nullable = false, length = 20)
    private String phoneNumber;

    @Column(name = "phone_suffix", nullable = false, unique = true, length = 10)
    private String phoneSuffix;

    @Column(name = "display_name", length = 100)
    private String displayName;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "contact_type", nullable = false, length = 20, columnDefinition = "VARCHAR(20)")
    private ContactType contactType = ContactType.UNKNOWN;

    @Column(name = "is_internal", nullable = false)
    private Boolean isInternal = false;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "agent_id")
    private Agent agent;

    @Column(columnDefinition = "TEXT")
    private String notes;

    @Column(name = "auto_discovered", nullable = false)
    private Boolean autoDiscovered = false;

    @Column(name = "message_count", nullable = false)
    private Integer messageCount = 0;

    @Column(name = "first_seen_at")
    private LocalDateTime firstSeenAt;

    @Column(name = "last_seen_at")
    private LocalDateTime lastSeenAt;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    public void prePersist() {
        if (id == null) id = java.util.UUID.randomUUID().toString();
        if (createdAt == null) createdAt = LocalDateTime.now();
        if (updatedAt == null) updatedAt = LocalDateTime.now();
        applyInternalFlag();
    }

    @PreUpdate
    public void preUpdate() {
        updatedAt = LocalDateTime.now();
        applyInternalFlag();
    }

    public void applyInternalFlag() {
        isInternal = contactType != null && contactType.isInternalByDefault();
    }
}
