package com.mimebd.wgms.repository;

import com.mimebd.wgms.entity.MessageReaction;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface MessageReactionRepository extends JpaRepository<MessageReaction, String> {
    boolean existsByReactionHash(String reactionHash);

    List<MessageReaction> findByMessage_IdInOrderByReactedAtAsc(Collection<String> messageIds);
}
