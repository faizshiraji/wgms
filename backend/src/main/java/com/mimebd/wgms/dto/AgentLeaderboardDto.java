package com.mimebd.wgms.dto;

import lombok.Data;

@Data
public class AgentLeaderboardDto {
    private int rank;
    private String agentId;
    private String agentName;
    private long totalTickets;
    private long resolvedTickets;
    private Double avgResponseMins;
    private double resolutionRate;
}
