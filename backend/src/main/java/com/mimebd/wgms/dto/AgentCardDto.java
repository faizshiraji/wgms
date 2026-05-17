package com.mimebd.wgms.dto;

import lombok.Data;

import java.util.List;

@Data
public class AgentCardDto {
    private String id;
    private String name;
    private String role;
    private String title;
    private String phoneNumber;
    private boolean online;
    private List<String> assignedGroups;
    private long openTickets;
    private long resolvedToday;
    private long messagesToday;
    private Double avgResponseMins;
    private double resolutionRate;
}
