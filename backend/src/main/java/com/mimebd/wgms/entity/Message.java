package com.mimebd.wgms.entity;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;

@Entity
@Table(name = "messages")
@Data
@NoArgsConstructor
public class Message {
    @Id
    private String id;
    
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "group_id")
    private Group group;
    
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sender_id")
    private Agent sender;
    
    @Column(name = "sender_raw", nullable = false, length = 100)
    private String senderRaw;
    
    @Column(name = "is_agent", nullable = false)
    private Boolean isAgent = false;
    
    @Column(name = "message_body", nullable = false, columnDefinition = "TEXT")
    private String messageBody;
    
    @Column(name = "sent_at", nullable = false)
    private LocalDateTime sentAt;
    
    @Column(length = 20)
    private String sentiment;
    
    @Column(length = 50)
    private String category;
    
    @Column(name = "message_hash", unique = true, length = 64)
    private String messageHash;

    @Column(name = "has_media", nullable = false)
    private Boolean hasMedia = false;

    @Column(name = "media_type", length = 30)
    private String mediaType;

    @Column(name = "media_mime", length = 100)
    private String mediaMime;

    @Column(name = "media_filename", length = 255)
    private String mediaFilename;

    @Column(name = "media_stored_as", length = 120)
    private String mediaStoredAs;
    
    @Column(name = "processed_at")
    private LocalDateTime processedAt;
    
    @Column(name = "created_at")
    private LocalDateTime createdAt;
    
    @PrePersist
    public void prePersist() {
        if (createdAt == null) createdAt = LocalDateTime.now();
        if (id == null) id = java.util.UUID.randomUUID().toString();
    }
}
