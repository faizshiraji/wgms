package com.mimebd.wgms.service;

import com.mimebd.wgms.dto.AnalysisFeedbackRequest;
import com.mimebd.wgms.entity.AnalysisFeedback;
import com.mimebd.wgms.entity.Message;
import com.mimebd.wgms.entity.Ticket;
import com.mimebd.wgms.repository.AnalysisFeedbackRepository;
import com.mimebd.wgms.repository.MessageRepository;
import com.mimebd.wgms.repository.TicketRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;

@Service
@RequiredArgsConstructor
public class AnalysisFeedbackService {

    private static final Set<String> VALID_TYPES = Set.of(
        "CORRECT", "FALSE_POSITIVE_TICKET", "MISSED_TICKET", "WRONG_RESOLVE", "GOOD_RESOLVE"
    );

    private final AnalysisFeedbackRepository feedbackRepository;
    private final TicketRepository ticketRepository;
    private final MessageRepository messageRepository;

    @Transactional
    public AnalysisFeedback submitForTicket(String ticketId, AnalysisFeedbackRequest req) {
        Ticket ticket = ticketRepository.findById(ticketId)
            .orElseThrow(() -> new IllegalArgumentException("Ticket not found"));
        String type = normalizeType(req.getFeedbackType());

        AnalysisFeedback fb = new AnalysisFeedback();
        fb.setTicket(ticket);
        fb.setFeedbackType(type);
        fb.setComment(req.getComment());
        if (req.getMessageId() != null) {
            Message msg = messageRepository.findById(req.getMessageId()).orElse(null);
            fb.setMessage(msg);
        }
        if ("GOOD_RESOLVE".equals(type) || "CORRECT".equals(type)) {
            ticket.setSuggestResolve(false);
            ticketRepository.save(ticket);
        }
        return feedbackRepository.save(fb);
    }

    private static String normalizeType(String type) {
        if (type == null || type.isBlank()) {
            throw new IllegalArgumentException("feedbackType is required");
        }
        String t = type.trim().toUpperCase();
        if (!VALID_TYPES.contains(t)) {
            throw new IllegalArgumentException("Invalid feedbackType: " + type);
        }
        return t;
    }
}
