package com.mimebd.wgms.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class AgentSummaryDto {
    private int totalAgents;
    private int onlineNow;
    private Double avgResponseMins;
    private Double avgResolutionRate;
}
