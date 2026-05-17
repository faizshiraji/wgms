package com.mimebd.wgms.repository;

import com.mimebd.wgms.entity.MessageAnalysis;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface MessageAnalysisRepository extends JpaRepository<MessageAnalysis, String> {
    Optional<MessageAnalysis> findByMessage_Id(String messageId);
}
