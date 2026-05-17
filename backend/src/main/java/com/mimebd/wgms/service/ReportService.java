package com.mimebd.wgms.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mimebd.wgms.entity.DailyReport;
import com.mimebd.wgms.entity.Group;
import com.mimebd.wgms.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class ReportService {
    private final DailyReportRepository reportRepository;
    private final TicketRepository ticketRepository;
    private final MessageRepository messageRepository;
    private final GroupRepository groupRepository;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public List<DailyReport> getRecentReports(String groupId) {
        if (groupId != null && !groupId.isBlank()) {
            return reportRepository.findTop30ByGroupIdOrderByReportDateDesc(groupId);
        }
        return reportRepository.findTop30ByOrderByReportDateDesc();
    }

    public DailyReport getByDate(LocalDate date, String groupId) {
        return findReport(date, groupId).orElseGet(() -> generateReportForDate(date, groupId));
    }

    @Scheduled(cron = "0 59 23 * * *")
    public void scheduledGenerate() {
        LocalDate today = LocalDate.now();
        log.info("Generating daily reports for {}", today);
        for (Group group : groupRepository.findByMonitorEnabledTrueAndWaGroupIdIsNotNull()) {
            generateReportForDate(today, group.getId());
        }
    }

    public DailyReport generateReportForDate(LocalDate date, String groupId) {
        LocalDateTime start = date.atStartOfDay();
        LocalDateTime end = start.plusDays(1);
        Group group = null;
        if (groupId != null && !groupId.isBlank()) {
            group = groupRepository.findById(groupId)
                .orElseThrow(() -> new IllegalArgumentException("Group not found: " + groupId));
        }

        DailyReport report = findReport(date, groupId).orElse(new DailyReport());
        report.setReportDate(date);
        report.setGroup(group);

        if (group != null) {
            report.setTotalMessages((int) messageRepository.countByGroupAndDateRange(groupId, start, end));
            report.setTotalTickets((int) ticketRepository.countByGroupAndDateRange(groupId, start, end));
            report.setResolvedTickets((int) ticketRepository.countByGroupStatusAndDateRange(groupId, "RESOLVED", start, end));
            report.setEscalatedTickets((int) ticketRepository.countByGroupStatusAndDateRange(groupId, "ESCALATED", start, end));
            Double avg = ticketRepository.avgResponseTimeForGroup(groupId, start, end);
            report.setAvgResponseMins(avg != null ? BigDecimal.valueOf(avg) : BigDecimal.ZERO);
        } else {
            report.setTotalMessages((int) messageRepository.countByDateRange(start, end));
            report.setTotalTickets((int) ticketRepository.countByDateRange(start, end));
            report.setResolvedTickets((int) ticketRepository.countByStatusAndDateRange("RESOLVED", start, end));
            report.setEscalatedTickets((int) ticketRepository.countByStatusAndDateRange("ESCALATED", start, end));
            Double avg = ticketRepository.avgResponseTime(start, end);
            report.setAvgResponseMins(avg != null ? BigDecimal.valueOf(avg) : BigDecimal.ZERO);
        }

        report.setGeneratedAt(LocalDateTime.now());
        try {
            Map<String, Object> detail = new LinkedHashMap<>();
            detail.put("date", date.toString());
            detail.put("groupId", groupId);
            detail.put("groupName", group != null ? group.getName() : "All Groups");
            if (group != null) {
                detail.put("sentimentBreakdown", getSentimentMap(groupId, start, end));
                detail.put("categoryBreakdown", getCategoryMap(groupId, start, end));
            } else {
                detail.put("sentimentBreakdown", getSentimentMap(null, start, end));
                detail.put("categoryBreakdown", getCategoryMap(null, start, end));
            }
            report.setReportJson(objectMapper.writeValueAsString(detail));
        } catch (Exception e) {
            log.error("Error generating report JSON", e);
        }

        return reportRepository.save(report);
    }

    private Optional<DailyReport> findReport(LocalDate date, String groupId) {
        if (groupId != null && !groupId.isBlank()) {
            return reportRepository.findByReportDateAndGroupId(date, groupId);
        }
        return reportRepository.findByReportDateAndGroupIsNull(date);
    }

    private Map<String, Long> getSentimentMap(String groupId, LocalDateTime start, LocalDateTime end) {
        Map<String, Long> map = new LinkedHashMap<>();
        List<Object[]> rows = groupId != null
            ? messageRepository.countBySentimentInRangeForGroup(groupId, start, end)
            : messageRepository.countBySentimentInRange(start, end);
        rows.forEach(row -> map.put((String) row[0], (Long) row[1]));
        return map;
    }

    private Map<String, Long> getCategoryMap(String groupId, LocalDateTime start, LocalDateTime end) {
        Map<String, Long> map = new LinkedHashMap<>();
        List<Object[]> rows = groupId != null
            ? messageRepository.countByCategoryInRangeForGroup(groupId, start, end)
            : messageRepository.countByCategoryInRange(start, end);
        rows.forEach(row -> map.put((String) row[0], (Long) row[1]));
        return map;
    }
}
