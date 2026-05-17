package com.mimebd.wgms.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class ReactionDto {
    private String emoji;
    private String reactorRaw;
    private String reactorLabel;
    private LocalDateTime reactedAt;
}
