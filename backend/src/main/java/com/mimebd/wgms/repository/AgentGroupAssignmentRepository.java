package com.mimebd.wgms.repository;

import com.mimebd.wgms.entity.AgentGroupAssignment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AgentGroupAssignmentRepository extends JpaRepository<AgentGroupAssignment, AgentGroupAssignment.AgentGroupId> {

    List<AgentGroupAssignment> findByAgentId(String agentId);

    void deleteByAgentId(String agentId);

    @Query("SELECT g.name FROM AgentGroupAssignment a JOIN Group g ON g.id = a.groupId WHERE a.agentId = :agentId ORDER BY g.name")
    List<String> findGroupNamesByAgentId(@Param("agentId") String agentId);

    @Query("SELECT a.groupId FROM AgentGroupAssignment a WHERE a.agentId = :agentId")
    List<String> findGroupIdsByAgentId(@Param("agentId") String agentId);
}
