package com.mimebd.wgms.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class IngestMessageDto {
    private String groupId;
    private String senderRaw;
    private Boolean isAgent;
    private String agentId;
    private String messageBody;
    private LocalDateTime sentAt;
    private String messageHash;
    private String sentiment;
    private String category;
    private Boolean hasMedia;
    private String mediaType;
    private String mediaMime;
    private String mediaFilename;
    private String mediaStoredAs;
}
