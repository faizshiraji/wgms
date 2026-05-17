package com.mimebd.wgms.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.List;

@Data
@AllArgsConstructor
public class AgentsOverviewDto {
    private AgentSummaryDto summary;
    private List<AgentCardDto> agents;
}
