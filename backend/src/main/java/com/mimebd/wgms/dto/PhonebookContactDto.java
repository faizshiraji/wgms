package com.mimebd.wgms.dto;

import com.mimebd.wgms.entity.ContactType;
import com.mimebd.wgms.entity.PhonebookContact;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Data
public class PhonebookContactDto {
    private String id;
    private String phoneNumber;
    private String displayName;
    private ContactType contactType;
    private boolean internal;
    private String agentId;
    private String agentName;
    private String notes;
    private boolean autoDiscovered;
    private int messageCount;
    private LocalDateTime firstSeenAt;
    private LocalDateTime lastSeenAt;
    private List<GroupSightingDto> groups;

    @Data
    public static class GroupSightingDto {
        private String groupId;
        private String groupName;
        private int messageCount;
        private LocalDateTime lastSeenAt;
    }

    public static PhonebookContactDto from(PhonebookContact c) {
        PhonebookContactDto dto = new PhonebookContactDto();
        dto.setId(c.getId());
        dto.setPhoneNumber(c.getPhoneNumber());
        dto.setDisplayName(c.getDisplayName());
        dto.setContactType(c.getContactType());
        dto.setInternal(Boolean.TRUE.equals(c.getIsInternal()));
        if (c.getAgent() != null) {
            dto.setAgentId(c.getAgent().getId());
            dto.setAgentName(c.getAgent().getName());
        }
        dto.setNotes(c.getNotes());
        dto.setAutoDiscovered(Boolean.TRUE.equals(c.getAutoDiscovered()));
        dto.setMessageCount(c.getMessageCount() != null ? c.getMessageCount() : 0);
        dto.setFirstSeenAt(c.getFirstSeenAt());
        dto.setLastSeenAt(c.getLastSeenAt());
        return dto;
    }
}
