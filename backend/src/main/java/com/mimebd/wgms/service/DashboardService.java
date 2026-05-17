package com.mimebd.wgms.service;

import com.mimebd.wgms.dto.DashboardStats;
import com.mimebd.wgms.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
public class DashboardService {
    private final TicketRepository ticketRepository;
    private final MessageRepository messageRepository;
    private final GroupRepository groupRepository;
    private final AgentRepository agentRepository;

    public DashboardStats getStats() {
        DashboardStats stats = new DashboardStats();
        LocalDateTime start = LocalDate.now().atStartOfDay();
        LocalDateTime end = start.plusDays(1);

        stats.setTotalTickets(ticketRepository.count());
        stats.setOpenTickets(ticketRepository.countByStatus("OPEN") + ticketRepository.countByStatus("IN_PROGRESS"));
        stats.setResolvedTickets(ticketRepository.countByStatus("RESOLVED"));
        stats.setEscalatedTickets(ticketRepository.countByStatus("ESCALATED"));
        stats.setTotalMessages(messageRepository.count());
        stats.setTotalGroups(groupRepository.count());
        stats.setTotalAgents(agentRepository.findByIsActiveTrueAndRoleNot("manager").size());
        stats.setAvgResponseMins(ticketRepository.avgResponseTime(start.minusDays(7), end));

        // Sentiment breakdown
        Map<String, Long> sentimentMap = new LinkedHashMap<>();
        messageRepository.countBySentimentInRange(start.minusDays(7), end)
            .forEach(row -> sentimentMap.put((String) row[0], (Long) row[1]));
        stats.setSentimentBreakdown(sentimentMap);

        // Category breakdown
        Map<String, Long> categoryMap = new LinkedHashMap<>();
        messageRepository.countByCategoryInRange(start.minusDays(7), end)
            .forEach(row -> categoryMap.put((String) row[0], (Long) row[1]));
        stats.setCategoryBreakdown(categoryMap);

        // Agent performance
        List<Map<String, Object>> agentPerf = new ArrayList<>();
        ticketRepository.getAgentPerformanceStats().forEach(row -> {
            Map<String, Object> ap = new LinkedHashMap<>();
            ap.put("agentId", row[0]);
            ap.put("agentName", row[1]);
            ap.put("totalTickets", row[2]);
            ap.put("resolvedTickets", row[3]);
            ap.put("avgResponseMins", row[4]);
            long total = row[2] != null ? ((Number) row[2]).longValue() : 0;
            long resolved = row[3] != null ? ((Number) row[3]).longValue() : 0;
            ap.put("resolutionRate", total > 0 ? (double) resolved / total * 100 : 0);
            agentPerf.add(ap);
        });
        stats.setAgentPerformance(agentPerf);

        // Recent tickets
        List<Map<String, Object>> recentTickets = new ArrayList<>();
        ticketRepository.findTop10ByOrderByCreatedAtDesc().forEach(t -> {
            Map<String, Object> ticket = new LinkedHashMap<>();
            ticket.put("id", t.getId());
            ticket.put("client", t.getClientIdentifier());
            ticket.put("status", t.getStatus());
            ticket.put("priority", t.getPriority());
            ticket.put("category", t.getCategory());
            ticket.put("createdAt", t.getCreatedAt());
            ticket.put("group", t.getGroup() != null ? t.getGroup().getName() : "N/A");
            recentTickets.add(ticket);
        });
        stats.setRecentTickets(recentTickets);

        return stats;
    }
}
