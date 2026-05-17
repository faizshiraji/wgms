package com.mimebd.wgms.repository;

import com.mimebd.wgms.entity.Message;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface MessageRepository extends JpaRepository<Message, String> {
    boolean existsByMessageHash(String hash);

    Optional<Message> findByMessageHash(String messageHash);

    long countByGroup_Id(String groupId);
    
    Page<Message> findByGroup_IdOrderBySentAtDesc(String groupId, Pageable pageable);
    
    @Query("SELECT COUNT(m) FROM Message m WHERE m.group.id = :groupId AND m.sentAt >= :since")
    long countByGroupSince(@Param("groupId") String groupId, @Param("since") LocalDateTime since);
    
    @Query("SELECT COUNT(m) FROM Message m WHERE m.sentAt BETWEEN :start AND :end")
    long countByDateRange(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    @Query("SELECT COUNT(m) FROM Message m WHERE m.group.id = :groupId AND m.sentAt BETWEEN :start AND :end")
    long countByGroupAndDateRange(@Param("groupId") String groupId, @Param("start") LocalDateTime start, @Param("end") LocalDateTime end);
    
    @Query("SELECT m.sentiment, COUNT(m) FROM Message m WHERE m.sentAt BETWEEN :start AND :end AND m.sentiment IS NOT NULL GROUP BY m.sentiment")
    List<Object[]> countBySentimentInRange(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    @Query("SELECT m.sentiment, COUNT(m) FROM Message m WHERE m.group.id = :groupId AND m.sentAt BETWEEN :start AND :end AND m.sentiment IS NOT NULL GROUP BY m.sentiment")
    List<Object[]> countBySentimentInRangeForGroup(@Param("groupId") String groupId, @Param("start") LocalDateTime start, @Param("end") LocalDateTime end);
    
    @Query("SELECT m.category, COUNT(m) FROM Message m WHERE m.sentAt BETWEEN :start AND :end AND m.category IS NOT NULL GROUP BY m.category ORDER BY COUNT(m) DESC")
    List<Object[]> countByCategoryInRange(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    @Query("SELECT m.category, COUNT(m) FROM Message m WHERE m.group.id = :groupId AND m.sentAt BETWEEN :start AND :end AND m.category IS NOT NULL GROUP BY m.category ORDER BY COUNT(m) DESC")
    List<Object[]> countByCategoryInRangeForGroup(@Param("groupId") String groupId, @Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    @Query("SELECT COUNT(m) FROM Message m WHERE m.isAgent = false AND m.sentAt BETWEEN :start AND :end")
    long countClientMessages(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    Page<Message> findBySender_IdOrderBySentAtDesc(String senderId, Pageable pageable);

    @Query("SELECT COUNT(m) FROM Message m WHERE m.sender.id = :agentId AND m.sentAt >= :since")
    long countBySender_IdAndSentAtAfter(@Param("agentId") String agentId, @Param("since") LocalDateTime since);

    @Query("SELECT COUNT(m) FROM Message m WHERE m.group.id IN :groupIds AND m.isAgent = true AND m.sentAt >= :since AND (m.sender.id = :agentId OR m.senderRaw LIKE CONCAT('%', :phoneSuffix))")
    long countAgentMessagesSince(@Param("agentId") String agentId, @Param("phoneSuffix") String phoneSuffix, @Param("groupIds") List<String> groupIds, @Param("since") LocalDateTime since);

    @Query("SELECT m FROM Message m WHERE m.sender.id = :agentId OR (LENGTH(REPLACE(REPLACE(m.senderRaw, '+', ''), ' ', '')) >= 10 AND m.senderRaw LIKE CONCAT('%', :phoneSuffix)) ORDER BY m.sentAt DESC")
    Page<Message> findByAgentIdentity(@Param("agentId") String agentId, @Param("phoneSuffix") String phoneSuffix, Pageable pageable);

    @Query("SELECT m FROM Message m WHERE m.group.id IN :groupIds AND m.isAgent = false AND m.sentAt >= :start")
    List<Message> findClientMessagesInGroupsSince(@Param("groupIds") List<String> groupIds, @Param("start") LocalDateTime start);

    @Query("SELECT m FROM Message m WHERE m.group.id = :groupId AND m.isAgent = true AND m.sentAt > :after AND (m.sender.id = :agentId OR m.senderRaw LIKE CONCAT('%', :phoneSuffix)) ORDER BY m.sentAt ASC")
    List<Message> findFirstAgentReplyAfter(@Param("groupId") String groupId, @Param("agentId") String agentId, @Param("phoneSuffix") String phoneSuffix, @Param("after") LocalDateTime after, Pageable pageable);

    @Modifying
    @Query(value = "UPDATE messages SET sender_id = :agentId, is_agent = 1 WHERE (sender_id IS NULL OR sender_id = :agentId) AND sender_raw REGEXP CONCAT('[0-9]*', :phoneSuffix, '$') AND LENGTH(REGEXP_REPLACE(sender_raw, '[^0-9]', '')) >= 10", nativeQuery = true)
    int linkMessagesToAgent(@Param("agentId") String agentId, @Param("phoneSuffix") String phoneSuffix);

    @Modifying
    @Query(value = "UPDATE messages SET is_agent = 1, sender_id = NULL WHERE sender_raw REGEXP CONCAT('[0-9]*', :phoneSuffix, '$') AND LENGTH(REGEXP_REPLACE(sender_raw, '[^0-9]', '')) >= 10", nativeQuery = true)
    int linkMessagesAsInternal(@Param("phoneSuffix") String phoneSuffix);

    @Query("SELECT DISTINCT m.senderRaw FROM Message m WHERE m.senderRaw IS NOT NULL")
    List<String> findDistinctSenderRaws();

    @Query("SELECT COUNT(m) FROM Message m WHERE m.sentAt >= :since AND (m.sender.id = :agentId OR (LENGTH(REPLACE(REPLACE(m.senderRaw, '+', ''), ' ', '')) >= 10 AND m.senderRaw LIKE CONCAT('%', :phoneSuffix)))")
    long countAgentMessagesByPhoneSince(@Param("agentId") String agentId, @Param("phoneSuffix") String phoneSuffix, @Param("since") LocalDateTime since);

    @Query("SELECT COUNT(m) FROM Message m WHERE m.sentAt >= :start AND (m.sender.id = :agentId OR (LENGTH(REPLACE(REPLACE(m.senderRaw, '+', ''), ' ', '')) >= 10 AND m.senderRaw LIKE CONCAT('%', :phoneSuffix)))")
    long countAgentMessagesToday(@Param("agentId") String agentId, @Param("phoneSuffix") String phoneSuffix, @Param("start") LocalDateTime start);

    @Query("SELECT DISTINCT m.group.id FROM Message m WHERE m.group IS NOT NULL AND (m.sender.id = :agentId OR (m.isAgent = true AND m.senderRaw LIKE CONCAT('%', :phoneSuffix)))")
    List<String> findDistinctGroupIdsByAgentActivity(@Param("agentId") String agentId, @Param("phoneSuffix") String phoneSuffix);

    @Query("SELECT m FROM Message m WHERE m.group.id IN :groupIds ORDER BY m.sentAt DESC")
    Page<Message> findByGroupIdInOrderBySentAtDesc(@Param("groupIds") List<String> groupIds, Pageable pageable);

    @Query("SELECT COUNT(m) FROM Message m WHERE m.group.id IN :groupIds AND m.sentAt >= :start")
    long countByGroupIdInAndSentAtAfter(@Param("groupIds") List<String> groupIds, @Param("start") LocalDateTime start);

    @Query("SELECT COUNT(m) FROM Message m WHERE m.group.id IN :groupIds AND m.sentAt >= :start AND (m.sender.id = :agentId OR (LENGTH(REPLACE(REPLACE(m.senderRaw, '+', ''), ' ', '')) >= 10 AND m.senderRaw LIKE CONCAT('%', :phoneSuffix)))")
    long countAgentMessagesInGroupsToday(@Param("agentId") String agentId, @Param("phoneSuffix") String phoneSuffix, @Param("groupIds") List<String> groupIds, @Param("start") LocalDateTime start);

    @Query("SELECT m FROM Message m WHERE m.group.id = :groupId AND m.sentAt >= :since AND (m.senderRaw = :clientId OR m.isAgent = true) ORDER BY m.sentAt DESC")
    List<Message> findThreadForClient(
        @Param("groupId") String groupId,
        @Param("clientId") String clientId,
        @Param("since") LocalDateTime since,
        Pageable pageable);
}
