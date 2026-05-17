package com.mimebd.wgms.dto;

import lombok.Data;

import java.util.List;

@Data
public class GroupCreateRequest {
    private String name;
    private String waGroupId;
    private Boolean monitorEnabled;
    /** WhatsApp mobile numbers to highlight and prioritize in this card (E.164 or local). */
    private List<String> watchPhoneNumbers;
}
