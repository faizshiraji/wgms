package com.mimebd.wgms.dto;

import com.mimebd.wgms.entity.ContactType;
import lombok.Data;

@Data
public class PhonebookUpsertRequest {
    private String phoneNumber;
    private String displayName;
    private ContactType contactType;
    private String agentId;
    private String notes;
}
