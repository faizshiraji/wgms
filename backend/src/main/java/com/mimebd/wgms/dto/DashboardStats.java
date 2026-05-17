package com.mimebd.wgms.dto;
import lombok.Data;
import java.util.List;
import java.util.Map;

@Data
public class DashboardStats {
    private long totalTickets;
    private long openTickets;
    private long resolvedTickets;
    private long escalatedTickets;
    private long totalMessages;
    private long totalGroups;
    private long totalAgents;
    private Double avgResponseMins;
    private Map<String, Long> sentimentBreakdown;
    private Map<String, Long> categoryBreakdown;
    private List<Map<String, Object>> agentPerformance;
    private List<Map<String, Object>> recentTickets;
}
