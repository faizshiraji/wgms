package com.mimebd.wgms.dto;

import lombok.Data;
import java.time.LocalDateTime;

@Data
public class IngestMessageRequest {
    private String groupId;
    private String senderRaw;
    private boolean isAgent;
    private String agentId;
    private String messageBody;
    private LocalDateTime sentAt;
    private String messageHash;
}
