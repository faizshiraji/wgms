package com.mimebd.wgms.repository;

import com.mimebd.wgms.entity.AnalysisFeedback;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface AnalysisFeedbackRepository extends JpaRepository<AnalysisFeedback, String> {
}
