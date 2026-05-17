package com.mimebd.wgms.service;

import com.mimebd.wgms.dto.IngestBatchResponse;
import com.mimebd.wgms.dto.IngestMessageDto;
import com.mimebd.wgms.entity.Agent;
import com.mimebd.wgms.entity.Group;
import com.mimebd.wgms.entity.Message;
import com.mimebd.wgms.util.PhoneUtil;
import com.mimebd.wgms.repository.AgentRepository;
import com.mimebd.wgms.repository.GroupRepository;
import com.mimebd.wgms.repository.MessageRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class MessageIngestService {

    private final MessageRepository messageRepository;
    private final GroupRepository groupRepository;
    private final AgentRepository agentRepository;
    private final PhonebookService phonebookService;
    private final ConversationNlpService conversationNlpService;

    @Transactional
    public IngestBatchResponse ingestBatch(List<IngestMessageDto> messages) {
        int ingested = 0, skipped = 0, ticketsCreated = 0;
        if (messages == null) return new IngestBatchResponse(0, 0, 0);

        for (IngestMessageDto dto : messages) {
            if (dto.getMessageHash() != null && messageRepository.existsByMessageHash(dto.getMessageHash())) {
                boolean upgraded = upgradeSenderOnResync(dto) || upgradeMediaOnResync(dto);
                if (upgraded) {
                    ingested++;
                } else {
                    skipped++;
                }
                continue;
            }
            Group group = groupRepository.findById(dto.getGroupId())
                .orElseThrow(() -> new IllegalArgumentException("Unknown group: " + dto.getGroupId()));

            Message msg = new Message();
            msg.setGroup(group);
            msg.setSenderRaw(dto.getSenderRaw() != null ? dto.getSenderRaw() : "Unknown");
            var resolution = phonebookService.resolveForIngest(
                msg.getSenderRaw(), group.getId(), dto.getSentAt() != null ? dto.getSentAt() : LocalDateTime.now());
            phonebookService.applyToMessage(msg, resolution);
            if (!Boolean.TRUE.equals(msg.getIsAgent())) {
                msg.setIsAgent(Boolean.TRUE.equals(dto.getIsAgent()));
                if (dto.getAgentId() != null) {
                    agentRepository.findById(dto.getAgentId()).ifPresent(a -> {
                        msg.setSender(a);
                        msg.setIsAgent(true);
                    });
                }
            }
            msg.setMessageBody(dto.getMessageBody() != null ? dto.getMessageBody() : "");
            applyMediaFields(msg, dto);
            msg.setSentAt(dto.getSentAt() != null ? dto.getSentAt() : LocalDateTime.now());
            msg.setMessageHash(dto.getMessageHash());
            msg.setSentiment(dto.getSentiment());
            msg.setCategory(dto.getCategory());
            msg.setProcessedAt(LocalDateTime.now());

            Message saved = messageRepository.save(msg);
            ingested++;

            if (!Boolean.TRUE.equals(saved.getIsAgent())) {
                ConversationNlpService.NlpIngestOutcome outcome = conversationNlpService.processIngestedMessage(saved);
                if (outcome.ticketCreated()) {
                    ticketsCreated++;
                }
            }
        }
        return new IngestBatchResponse(ingested, skipped, ticketsCreated);
    }

    /** Re-sync may attach media that was skipped when only text was ingested. */
    private boolean upgradeMediaOnResync(IngestMessageDto dto) {
        if (dto.getMessageHash() == null || !Boolean.TRUE.equals(dto.getHasMedia())) {
            return false;
        }
        return messageRepository.findByMessageHash(dto.getMessageHash())
            .map(existing -> {
                if (Boolean.TRUE.equals(existing.getHasMedia()) && existing.getMediaStoredAs() != null) {
                    return false;
                }
                applyMediaFields(existing, dto);
                if (dto.getMessageBody() != null && !dto.getMessageBody().isBlank()) {
                    String body = existing.getMessageBody();
                    if (body == null || body.isBlank() || body.startsWith("[")) {
                        existing.setMessageBody(dto.getMessageBody());
                    }
                }
                messageRepository.save(existing);
                return true;
            })
            .orElse(false);
    }

    /** Re-sync may send a real phone where the first ingest stored a WhatsApp LID. */
    private boolean upgradeSenderOnResync(IngestMessageDto dto) {
        if (dto.getMessageHash() == null || dto.getSenderRaw() == null) return false;
        String incoming = dto.getSenderRaw();
        if (PhoneUtil.waParticipantDigits(incoming).length() < 10) return false;

        return messageRepository.findByMessageHash(dto.getMessageHash())
            .map(existing -> {
                String previousRaw = existing.getSenderRaw();
                String oldDigits = PhoneUtil.waParticipantDigits(previousRaw);
                if (oldDigits.length() >= 10 && PhoneUtil.matches(previousRaw, incoming)) {
                    return false;
                }
                existing.setSenderRaw(incoming);
                var resolution = phonebookService.resolveForIngest(
                    incoming,
                    existing.getGroup() != null ? existing.getGroup().getId() : null,
                    existing.getSentAt());
                phonebookService.applyToMessage(existing, resolution);
                messageRepository.save(existing);
                if (PhoneUtil.isLikelyPhone(incoming) && previousRaw != null && !previousRaw.equals(incoming)) {
                    String newClientId = PhoneUtil.digitsOnly(PhoneUtil.formatDisplayPhone(incoming));
                    phonebookService.rewriteTicketsClientId(previousRaw, newClientId);
                }
                return true;
            })
            .orElse(false);
    }

    static String analyzeSentiment(String text) {
        if (text == null || text.isBlank()) return "NEUTRAL";
        String lower = text.toLowerCase(Locale.ROOT);
        if (lower.matches(".*(terrible|horrible|worst|angry|furious|unacceptable).*")) return "FRUSTRATED";
        if (lower.matches(".*(bad|slow|broken|not working|disappointed|frustrated).*")) return "NEGATIVE";
        if (lower.matches(".*(thanks|thank you|great|good|resolved|fixed).*")) return "POSITIVE";
        return "NEUTRAL";
    }

    private static void applyMediaFields(Message msg, IngestMessageDto dto) {
        boolean hasMedia = Boolean.TRUE.equals(dto.getHasMedia());
        msg.setHasMedia(hasMedia);
        if (!hasMedia) {
            return;
        }
        msg.setMediaType(dto.getMediaType());
        msg.setMediaMime(dto.getMediaMime());
        msg.setMediaFilename(dto.getMediaFilename());
        msg.setMediaStoredAs(dto.getMediaStoredAs());
    }

    static String categorize(String text) {
        if (text == null) return "GENERAL_QUERY";
        String lower = text.toLowerCase(Locale.ROOT);
        if (lower.contains("invoice") || lower.contains("bill") || lower.contains("payment")) return "BILLING";
        if (lower.contains("not working") || lower.contains("error") || lower.contains("down")) return "TECHNICAL_ISSUE";
        if (lower.contains("urgent") || lower.contains("asap") || lower.contains("escalate")) return "ESCALATION";
        if (lower.contains("complaint") || lower.contains("terrible")) return "COMPLAINT";
        return "GENERAL_QUERY";
    }
}
