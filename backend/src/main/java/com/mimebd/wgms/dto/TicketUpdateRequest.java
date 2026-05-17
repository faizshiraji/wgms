package com.mimebd.wgms.dto;
import lombok.Data;
@Data
public class TicketUpdateRequest {
    private String status;
    private String priority;
    private String assignedAgentId;
}
