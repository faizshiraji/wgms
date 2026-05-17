package com.mimebd.wgms.dto;

import lombok.Data;

import java.util.List;

@Data
public class CreateAgentRequest {
    private String name;
    private String phoneNumber;
    private String title;
    private List<String> groupIds;
}
