package com.mimebd.wgms.controller;

import com.mimebd.wgms.dto.ApiResponse;
import com.mimebd.wgms.entity.DailyReport;
import com.mimebd.wgms.service.ReportService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/reports")
@RequiredArgsConstructor
public class ReportController {
    private final ReportService reportService;
    
    @GetMapping
    public ResponseEntity<ApiResponse<List<DailyReport>>> getAll(
            @RequestParam(required = false) String groupId) {
        return ResponseEntity.ok(ApiResponse.ok(reportService.getRecentReports(groupId)));
    }
    
    @GetMapping("/daily")
    public ResponseEntity<ApiResponse<DailyReport>> getDaily(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) String groupId) {
        if (date == null) date = LocalDate.now();
        return ResponseEntity.ok(ApiResponse.ok(reportService.getByDate(date, groupId)));
    }
    
    @PostMapping("/generate")
    public ResponseEntity<ApiResponse<DailyReport>> generate(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) String groupId) {
        if (date == null) date = LocalDate.now();
        if (groupId == null || groupId.isBlank()) {
            return ResponseEntity.badRequest().body(ApiResponse.error("groupId is required"));
        }
        return ResponseEntity.ok(ApiResponse.ok(reportService.generateReportForDate(date, groupId)));
    }
}
