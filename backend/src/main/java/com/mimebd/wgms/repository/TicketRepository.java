package com.mimebd.wgms.repository;

import com.mimebd.wgms.entity.Ticket;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface TicketRepository extends JpaRepository<Ticket, String> {
    Page<Ticket> findByStatus(String status, Pageable pageable);
    Page<Ticket> findByGroupId(String groupId, Pageable pageable);
    Page<Ticket> findByAssignedAgentId(String agentId, Pageable pageable);

    Page<Ticket> findByAssignedAgentIdAndStatus(String agentId, String status, Pageable pageable);

    long countByAssignedAgentId(String agentId);

    long countByAssignedAgentIdAndStatus(String agentId, String status);

    @Query("SELECT COUNT(t) FROM Ticket t WHERE t.assignedAgent.id = :agentId AND t.status IN ('OPEN', 'IN_PROGRESS')")
    long countOpenByAgentId(@Param("agentId") String agentId);

    @Query("SELECT COUNT(t) FROM Ticket t WHERE t.assignedAgent.id = :agentId AND t.status = 'RESOLVED' AND t.resolvedAt >= :start")
    long countResolvedTodayByAgentId(@Param("agentId") String agentId, @Param("start") LocalDateTime start);

    @Query("SELECT AVG(t.responseTimeMins) FROM Ticket t WHERE t.assignedAgent.id = :agentId AND t.responseTimeMins IS NOT NULL")
    Double avgResponseTimeByAgentId(@Param("agentId") String agentId);

    @Query("SELECT DISTINCT g.name FROM Ticket t JOIN t.group g WHERE t.assignedAgent.id = :agentId AND g.name IS NOT NULL")
    List<String> findDistinctGroupNamesByAgentId(@Param("agentId") String agentId);
    
    long countByStatus(String status);

    @Query("SELECT COUNT(t) FROM Ticket t WHERE t.group.id = :groupId AND t.status IN ('OPEN', 'IN_PROGRESS')")
    long countOpenByGroupId(@Param("groupId") String groupId);
    
    @Query("SELECT COUNT(t) FROM Ticket t WHERE t.createdAt BETWEEN :start AND :end")
    long countByDateRange(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    @Query("SELECT COUNT(t) FROM Ticket t WHERE t.group.id = :groupId AND t.createdAt BETWEEN :start AND :end")
    long countByGroupAndDateRange(@Param("groupId") String groupId, @Param("start") LocalDateTime start, @Param("end") LocalDateTime end);
    
    @Query("SELECT COUNT(t) FROM Ticket t WHERE t.status = :status AND t.createdAt BETWEEN :start AND :end")
    long countByStatusAndDateRange(@Param("status") String status, @Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    @Query("SELECT COUNT(t) FROM Ticket t WHERE t.group.id = :groupId AND t.status = :status AND t.createdAt BETWEEN :start AND :end")
    long countByGroupStatusAndDateRange(@Param("groupId") String groupId, @Param("status") String status, @Param("start") LocalDateTime start, @Param("end") LocalDateTime end);
    
    @Query("SELECT AVG(t.responseTimeMins) FROM Ticket t WHERE t.responseTimeMins IS NOT NULL AND t.createdAt BETWEEN :start AND :end")
    Double avgResponseTime(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    @Query("SELECT AVG(t.responseTimeMins) FROM Ticket t WHERE t.group.id = :groupId AND t.responseTimeMins IS NOT NULL AND t.createdAt BETWEEN :start AND :end")
    Double avgResponseTimeForGroup(@Param("groupId") String groupId, @Param("start") LocalDateTime start, @Param("end") LocalDateTime end);
    
    @Query("SELECT t.assignedAgent.id, t.assignedAgent.name, COUNT(t), SUM(CASE WHEN t.status = 'RESOLVED' THEN 1 ELSE 0 END), AVG(t.responseTimeMins) FROM Ticket t WHERE t.assignedAgent IS NOT NULL GROUP BY t.assignedAgent.id, t.assignedAgent.name")
    List<Object[]> getAgentPerformanceStats();

    List<Ticket> findTop10ByOrderByCreatedAtDesc();

    @Query("SELECT COUNT(t) FROM Ticket t WHERE t.group.id IN :groupIds")
    long countByGroupIdIn(@Param("groupIds") List<String> groupIds);

    @Query("SELECT COUNT(t) FROM Ticket t WHERE t.group.id IN :groupIds AND t.status = :status")
    long countByGroupIdInAndStatus(@Param("groupIds") List<String> groupIds, @Param("status") String status);

    @Query("SELECT COUNT(t) FROM Ticket t WHERE t.group.id IN :groupIds AND t.status IN ('OPEN', 'IN_PROGRESS')")
    long countOpenByGroupIdIn(@Param("groupIds") List<String> groupIds);

    @Query("SELECT COUNT(t) FROM Ticket t WHERE t.group.id IN :groupIds AND t.status = 'RESOLVED' AND t.resolvedAt >= :start")
    long countResolvedTodayByGroupIdIn(@Param("groupIds") List<String> groupIds, @Param("start") LocalDateTime start);

    @Query("SELECT AVG(t.responseTimeMins) FROM Ticket t WHERE t.group.id IN :groupIds AND t.responseTimeMins IS NOT NULL")
    Double avgResponseTimeByGroupIdIn(@Param("groupIds") List<String> groupIds);

    boolean existsByGroup_IdAndClientIdentifierAndStatusIn(String groupId, String clientIdentifier, List<String> statuses);

    Optional<Ticket> findFirstByGroup_IdAndClientIdentifierAndStatusInOrderByCreatedAtDesc(
        String groupId, String clientIdentifier, List<String> statuses);

    @Query(
        value = "SELECT DISTINCT t FROM Ticket t LEFT JOIN FETCH t.group LEFT JOIN FETCH t.assignedAgent",
        countQuery = "SELECT COUNT(t) FROM Ticket t")
    Page<Ticket> findAllWithDetails(Pageable pageable);

    @Query(
        value = "SELECT DISTINCT t FROM Ticket t LEFT JOIN FETCH t.group LEFT JOIN FETCH t.assignedAgent WHERE t.status = :status",
        countQuery = "SELECT COUNT(t) FROM Ticket t WHERE t.status = :status")
    Page<Ticket> findByStatusWithDetails(@Param("status") String status, Pageable pageable);

    @Query(
        value = "SELECT DISTINCT t FROM Ticket t LEFT JOIN FETCH t.group LEFT JOIN FETCH t.assignedAgent WHERE t.group.id = :groupId",
        countQuery = "SELECT COUNT(t) FROM Ticket t WHERE t.group.id = :groupId")
    Page<Ticket> findByGroupIdWithDetails(@Param("groupId") String groupId, Pageable pageable);

    @Query(
        value = "SELECT DISTINCT t FROM Ticket t LEFT JOIN FETCH t.group LEFT JOIN FETCH t.assignedAgent WHERE t.assignedAgent.id = :agentId",
        countQuery = "SELECT COUNT(t) FROM Ticket t WHERE t.assignedAgent.id = :agentId")
    Page<Ticket> findByAssignedAgentIdWithDetails(@Param("agentId") String agentId, Pageable pageable);

    @Query(
        value = "SELECT DISTINCT t FROM Ticket t LEFT JOIN FETCH t.group LEFT JOIN FETCH t.assignedAgent WHERE t.assignedAgent.id = :agentId AND t.status = :status",
        countQuery = "SELECT COUNT(t) FROM Ticket t WHERE t.assignedAgent.id = :agentId AND t.status = :status")
    Page<Ticket> findByAssignedAgentIdAndStatusWithDetails(
        @Param("agentId") String agentId, @Param("status") String status, Pageable pageable);

    @Query("SELECT t FROM Ticket t LEFT JOIN FETCH t.group LEFT JOIN FETCH t.assignedAgent WHERE t.id = :id")
    Optional<Ticket> findByIdWithDetails(@Param("id") String id);

    @Modifying
    @Query("UPDATE Ticket t SET t.clientIdentifier = :newId WHERE t.clientIdentifier = :oldId")
    int updateClientIdentifier(@Param("oldId") String oldId, @Param("newId") String newId);
}
