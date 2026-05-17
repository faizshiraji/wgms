package com.mimebd.wgms.service;

import com.mimebd.wgms.config.NlpProperties;
import com.mimebd.wgms.entity.Message;
import com.mimebd.wgms.entity.MessageAnalysis;
import com.mimebd.wgms.entity.Ticket;
import com.mimebd.wgms.nlp.*;
import com.mimebd.wgms.repository.MessageAnalysisRepository;
import com.mimebd.wgms.repository.MessageRepository;
import com.mimebd.wgms.repository.TicketRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
@Slf4j
public class ConversationNlpService {

    private final NlpProperties nlpProperties;
    private final MessageAnalyzer messageAnalyzer;
    private final ThreadTicketPolicy threadTicketPolicy;
    private final MessageRepository messageRepository;
    private final MessageAnalysisRepository messageAnalysisRepository;
    private final TicketRepository ticketRepository;
    private final PhonebookService phonebookService;

    @Transactional
    public NlpIngestOutcome processIngestedMessage(Message saved) {
        if (!nlpProperties.isEnabled()) {
            return NlpIngestOutcome.none();
        }

        AnalysisResult analysis = messageAnalyzer.analyze(
            saved.getMessageBody(),
            Boolean.TRUE.equals(saved.getIsAgent())
        );

        saved.setSentiment(analysis.getSentiment());
        saved.setCategory(analysis.getCategory());
        messageRepository.save(saved);

        List<Message> thread = loadThread(saved);
        String clientId = saved.getSenderRaw() != null ? saved.getSenderRaw() : "Unknown";
        Ticket openTicket = findOpenTicket(saved.getGroup().getId(), clientId);

        ThreadDecision decision = threadTicketPolicy.decide(analysis, saved, thread, openTicket);
        persistAnalysis(saved, analysis, decision);

        boolean ticketCreated = false;
        boolean ticketUpdated = false;

        switch (decision.getAction()) {
            case CREATE_TICKET -> ticketCreated = createTicket(saved, analysis, decision);
            case APPEND_TICKET -> ticketUpdated = appendTicket(openTicket, saved, analysis);
            case ESCALATE_PRIORITY -> ticketUpdated = escalateTicket(openTicket, analysis);
            case SUGGEST_RESOLVE -> ticketUpdated = suggestResolve(openTicket, saved, analysis, decision);
            case AUTO_RESOLVE -> ticketUpdated = autoResolve(openTicket, saved, analysis, decision);
            default -> { }
        }

        return new NlpIngestOutcome(ticketCreated, ticketUpdated, decision.getAction().name());
    }

    private List<Message> loadThread(Message current) {
        if (current.getGroup() == null) return List.of();
        LocalDateTime since = LocalDateTime.now().minusMinutes(nlpProperties.getThreadWindowMinutes());
        String clientId = current.getSenderRaw();
        return messageRepository.findThreadForClient(
            current.getGroup().getId(),
            clientId,
            since,
            PageRequest.of(0, nlpProperties.getThreadMaxMessages())
        );
    }

    private Ticket findOpenTicket(String groupId, String clientId) {
        return ticketRepository
            .findFirstByGroup_IdAndClientIdentifierAndStatusInOrderByCreatedAtDesc(
                groupId, clientId, List.of("OPEN", "IN_PROGRESS"))
            .orElse(null);
    }

    private void persistAnalysis(Message saved, AnalysisResult analysis, ThreadDecision decision) {
        MessageAnalysis row = new MessageAnalysis();
        row.setMessage(saved);
        row.setIntent(analysis.getIntent().name());
        row.setUrgency(analysis.getUrgency());
        row.setTicketWorthyScore(bd(analysis.getTicketWorthyScore()));
        row.setResolutionSignalScore(bd(analysis.getResolutionSignalScore()));
        row.setSentiment(analysis.getSentiment());
        row.setCategory(analysis.getCategory());
        row.setModelVersion(nlpProperties.getModelVersion());
        row.setDecisionAction(decision.getAction().name());
        row.setDecisionReason(decision.getReason());
        messageAnalysisRepository.save(row);
    }

    private boolean createTicket(Message msg, AnalysisResult analysis, ThreadDecision decision) {
        if (msg.getGroup() == null || Boolean.TRUE.equals(msg.getIsAgent())) return false;
        String clientId = phonebookService.canonicalClientId(msg.getSenderRaw(), msg.getId());
        if (ticketRepository.existsByGroup_IdAndClientIdentifierAndStatusIn(
            msg.getGroup().getId(), clientId, List.of("OPEN", "IN_PROGRESS", "PENDING_CLIENT"))) {
            return false;
        }
        Ticket ticket = new Ticket();
        ticket.setGroup(msg.getGroup());
        ticket.setClientIdentifier(clientId);
        ticket.setStatus("OPEN");
        ticket.setPriority(priorityFromUrgency(analysis.getUrgency(), analysis.getSentiment()));
        ticket.setCategory(analysis.getCategory());
        ticket.setSourceMessageId(msg.getId());
        ticket.setConversationExcerpt(excerpt(msg.getMessageBody()));
        ticket.setResolutionReason("NLP: " + decision.getReason());
        ticketRepository.save(ticket);
        log.info("NLP created ticket {} for client {}", ticket.getId(), clientId);
        return true;
    }

    private boolean appendTicket(Ticket ticket, Message msg, AnalysisResult analysis) {
        if (ticket == null) return false;
        ticket.setConversationExcerpt(excerpt(msg.getMessageBody()));
        ticket.setUpdatedAt(LocalDateTime.now());
        if (analysis.getUrgency() >= 4) {
            ticket.setPriority("HIGH");
        }
        ticketRepository.save(ticket);
        return true;
    }

    private boolean escalateTicket(Ticket ticket, AnalysisResult analysis) {
        if (ticket == null) return false;
        ticket.setPriority(priorityFromUrgency(analysis.getUrgency(), analysis.getSentiment()));
        ticket.setStatus("ESCALATED");
        ticketRepository.save(ticket);
        return true;
    }

    private boolean suggestResolve(Ticket ticket, Message msg, AnalysisResult analysis, ThreadDecision decision) {
        if (ticket == null) return false;
        ticket.setSuggestResolve(true);
        ticket.setResolutionConfidence(bd(decision.getConfidence()));
        ticket.setResolutionReason("NLP suggest: " + decision.getReason());
        ticket.setSourceMessageId(msg.getId());
        ticketRepository.save(ticket);
        return true;
    }

    private boolean autoResolve(Ticket ticket, Message msg, AnalysisResult analysis, ThreadDecision decision) {
        if (ticket == null) return false;
        ticket.setStatus("RESOLVED");
        ticket.setSuggestResolve(false);
        ticket.setAutoResolved(true);
        ticket.setResolvedAt(LocalDateTime.now());
        ticket.setResolutionConfidence(bd(decision.getConfidence()));
        ticket.setResolutionReason("NLP auto: " + decision.getReason());
        ticket.setSourceMessageId(msg.getId());
        ticketRepository.save(ticket);
        log.info("NLP auto-resolved ticket {}", ticket.getId());
        return true;
    }

    private static String priorityFromUrgency(int urgency, String sentiment) {
        if (urgency >= 5 || "FRUSTRATED".equals(sentiment)) return "HIGH";
        if (urgency >= 3) return "MEDIUM";
        return "LOW";
    }

    private static String excerpt(String body) {
        if (body == null) return "";
        return body.length() > 500 ? body.substring(0, 500) : body;
    }

    private static BigDecimal bd(double v) {
        return BigDecimal.valueOf(v).setScale(4, RoundingMode.HALF_UP);
    }

    public record NlpIngestOutcome(boolean ticketCreated, boolean ticketUpdated, String action) {
        public static NlpIngestOutcome none() {
            return new NlpIngestOutcome(false, false, "NONE");
        }
    }
}
