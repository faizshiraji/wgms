package com.mimebd.wgms.repository;

import com.mimebd.wgms.entity.DailyReport;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface DailyReportRepository extends JpaRepository<DailyReport, String> {
    Optional<DailyReport> findByReportDateAndGroupIsNull(LocalDate date);
    Optional<DailyReport> findByReportDateAndGroupId(LocalDate date, String groupId);
    List<DailyReport> findTop30ByGroupIdOrderByReportDateDesc(String groupId);
    List<DailyReport> findTop30ByOrderByReportDateDesc();
}
