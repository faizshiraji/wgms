package com.mimebd.wgms.dto;

import com.mimebd.wgms.entity.Ticket;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class TicketDto {
    private String id;
    private String clientIdentifier;
    private String clientPhone;
    private String clientDisplayName;
    private String clientLabel;
    private boolean clientWhatsAppLid;
    private String status;
    private String priority;
    private String category;
    private String conversationExcerpt;
    private Integer responseTimeMins;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime resolvedAt;
    private String groupId;
    private String groupName;
    private String assignedAgentId;
    private String assignedAgentName;
    private Boolean suggestResolve;
    private BigDecimal resolutionConfidence;
    private Boolean autoResolved;
    private String resolutionReason;
    private String sourceMessageId;

    public static TicketDto from(Ticket t) {
        TicketDto dto = new TicketDto();
        dto.setId(t.getId());
        dto.setClientIdentifier(t.getClientIdentifier());
        dto.setStatus(t.getStatus());
        dto.setPriority(t.getPriority());
        dto.setCategory(t.getCategory());
        dto.setConversationExcerpt(t.getConversationExcerpt());
        dto.setResponseTimeMins(t.getResponseTimeMins());
        dto.setCreatedAt(t.getCreatedAt());
        dto.setUpdatedAt(t.getUpdatedAt());
        dto.setResolvedAt(t.getResolvedAt());
        dto.setSuggestResolve(t.getSuggestResolve());
        dto.setResolutionConfidence(t.getResolutionConfidence());
        dto.setAutoResolved(t.getAutoResolved());
        dto.setResolutionReason(t.getResolutionReason());
        dto.setSourceMessageId(t.getSourceMessageId());
        if (t.getGroup() != null) {
            dto.setGroupId(t.getGroup().getId());
            dto.setGroupName(t.getGroup().getName());
        }
        if (t.getAssignedAgent() != null) {
            dto.setAssignedAgentId(t.getAssignedAgent().getId());
            dto.setAssignedAgentName(t.getAssignedAgent().getName());
        }
        return dto;
    }
}
