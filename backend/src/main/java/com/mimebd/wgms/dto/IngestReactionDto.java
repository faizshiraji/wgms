package com.mimebd.wgms.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class IngestReactionDto {
    private String groupId;
    private String parentMessageHash;
    private String reactorRaw;
    private String emoji;
    private LocalDateTime reactedAt;
    private String reactionHash;
}
