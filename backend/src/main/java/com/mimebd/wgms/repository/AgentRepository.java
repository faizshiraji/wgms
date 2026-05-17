package com.mimebd.wgms.repository;

import com.mimebd.wgms.entity.Agent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;

@Repository
public interface AgentRepository extends JpaRepository<Agent, String> {
    Optional<Agent> findByUsername(String username);
    List<Agent> findByIsActiveTrueAndRoleNot(String role);
    List<Agent> findByIsActiveTrue();

    boolean existsByPhoneNumber(String phoneNumber);
}
