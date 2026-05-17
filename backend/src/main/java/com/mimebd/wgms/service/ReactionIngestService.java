package com.mimebd.wgms.service;

import com.mimebd.wgms.dto.IngestReactionDto;
import com.mimebd.wgms.dto.IngestReactionsResponse;
import com.mimebd.wgms.entity.Group;
import com.mimebd.wgms.entity.Message;
import com.mimebd.wgms.entity.MessageReaction;
import com.mimebd.wgms.repository.GroupRepository;
import com.mimebd.wgms.repository.MessageReactionRepository;
import com.mimebd.wgms.repository.MessageRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class ReactionIngestService {

    private final MessageReactionRepository reactionRepository;
    private final MessageRepository messageRepository;
    private final GroupRepository groupRepository;
    private final PhonebookService phonebookService;

    @Transactional
    public IngestReactionsResponse ingestBatch(List<IngestReactionDto> reactions) {
        int ingested = 0;
        int skipped = 0;
        int orphaned = 0;
        if (reactions == null) {
            return new IngestReactionsResponse(0, 0, 0);
        }

        for (IngestReactionDto dto : reactions) {
            if (dto.getReactionHash() == null || dto.getReactionHash().isBlank()) {
                skipped++;
                continue;
            }
            if (reactionRepository.existsByReactionHash(dto.getReactionHash())) {
                skipped++;
                continue;
            }
            if (dto.getParentMessageHash() == null || dto.getEmoji() == null || dto.getEmoji().isBlank()) {
                skipped++;
                continue;
            }

            Message parent = messageRepository.findByMessageHash(dto.getParentMessageHash()).orElse(null);
            if (parent == null) {
                orphaned++;
                continue;
            }

            Group group = parent.getGroup();
            if (dto.getGroupId() != null) {
                group = groupRepository.findById(dto.getGroupId()).orElse(group);
            }
            if (group == null) {
                orphaned++;
                continue;
            }

            MessageReaction reaction = new MessageReaction();
            reaction.setMessage(parent);
            reaction.setGroup(group);
            reaction.setParentMessageHash(dto.getParentMessageHash());
            reaction.setReactionHash(dto.getReactionHash());
            reaction.setReactorRaw(dto.getReactorRaw() != null ? dto.getReactorRaw() : "Unknown");
            reaction.setEmoji(dto.getEmoji().trim());
            reaction.setReactedAt(dto.getReactedAt() != null ? dto.getReactedAt() : LocalDateTime.now());
            reactionRepository.save(reaction);
            ingested++;
        }

        if (orphaned > 0) {
            log.debug("Reaction ingest: {} orphaned (parent message not in DB yet)", orphaned);
        }
        return new IngestReactionsResponse(ingested, skipped, orphaned);
    }

    public void enrichMessageReactions(List<com.mimebd.wgms.dto.MessageDto> messages, String groupId) {
        if (messages == null || messages.isEmpty()) {
            return;
        }
        List<String> ids = messages.stream().map(com.mimebd.wgms.dto.MessageDto::getId).toList();
        var byMessageId = reactionRepository.findByMessage_IdInOrderByReactedAtAsc(ids).stream()
            .collect(java.util.stream.Collectors.groupingBy(r -> r.getMessage().getId()));

        for (var dto : messages) {
            List<MessageReaction> rows = byMessageId.getOrDefault(dto.getId(), List.of());
            dto.setReactions(rows.stream().map(r -> {
                var rd = new com.mimebd.wgms.dto.ReactionDto();
                rd.setEmoji(r.getEmoji());
                rd.setReactorRaw(r.getReactorRaw());
                rd.setReactedAt(r.getReactedAt());
                var display = phonebookService.resolveClientDisplay(r.getReactorRaw(), null);
                rd.setReactorLabel(display.getLabel());
                return rd;
            }).toList());
        }
    }
}
