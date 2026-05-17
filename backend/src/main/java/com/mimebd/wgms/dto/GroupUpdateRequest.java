package com.mimebd.wgms.dto;

import lombok.Data;

import java.util.List;

@Data
public class GroupUpdateRequest {
    private String name;
    private String waGroupId;
    private Boolean isActive;
    private Boolean monitorEnabled;
    private List<String> watchPhoneNumbers;
}
