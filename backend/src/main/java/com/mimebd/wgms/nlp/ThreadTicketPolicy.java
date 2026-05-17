package com.mimebd.wgms.nlp;

import com.mimebd.wgms.config.NlpProperties;
import com.mimebd.wgms.entity.Message;
import com.mimebd.wgms.entity.Ticket;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

@Component
@RequiredArgsConstructor
public class ThreadTicketPolicy {

    private final NlpProperties props;
    private final MessageAnalyzer messageAnalyzer;

    public ThreadDecision decide(
            AnalysisResult current,
            Message message,
            List<Message> threadMessages,
            Ticket openTicket) {

        boolean isAgent = Boolean.TRUE.equals(message.getIsAgent());

        if (openTicket != null) {
            return decideForOpenTicket(current, message, threadMessages, openTicket, isAgent);
        }

        if (isAgent) {
            return ThreadDecision.builder()
                .action(TicketAction.NONE)
                .reason("Agent message — no new ticket")
                .confidence(1.0)
                .build();
        }

        if (current.getTicketWorthyScore() >= props.getTicketThreshold()) {
            return ThreadDecision.builder()
                .action(TicketAction.CREATE_TICKET)
                .reason("Ticket-worthy score " + fmt(current.getTicketWorthyScore()) + " >= " + props.getTicketThreshold())
                .confidence(current.getTicketWorthyScore())
                .build();
        }

        if (clientBurstSupport(threadMessages, props.getThreadWindowMinutes())) {
            return ThreadDecision.builder()
                .action(TicketAction.CREATE_TICKET)
                .reason("Multiple client messages in thread window")
                .confidence(0.6)
                .build();
        }

        return ThreadDecision.builder()
            .action(TicketAction.NONE)
            .reason("Below ticket threshold")
            .confidence(1.0 - current.getTicketWorthyScore())
            .build();
    }

    private ThreadDecision decideForOpenTicket(
            AnalysisResult current,
            Message message,
            List<Message> threadMessages,
            Ticket openTicket,
            boolean isAgent) {

        if (current.getUrgency() >= 4 && !"HIGH".equals(openTicket.getPriority())) {
            return ThreadDecision.builder()
                .action(TicketAction.ESCALATE_PRIORITY)
                .reason("High urgency detected")
                .confidence(0.75)
                .build();
        }

        if (!isAgent && current.getIntent() == MessageIntent.SUPPORT_REQUEST
            && current.getTicketWorthyScore() >= 0.4) {
            return ThreadDecision.builder()
                .action(TicketAction.APPEND_TICKET)
                .reason("Additional client support message")
                .confidence(current.getTicketWorthyScore())
                .build();
        }

        double resolveScore = current.getResolutionSignalScore();
        if (resolveScore >= props.getAutoResolveThreshold() && !isAgent
            && current.getIntent() == MessageIntent.CLOSURE) {
            if (props.isAutoResolveEnabled()) {
                return ThreadDecision.builder()
                    .action(TicketAction.AUTO_RESOLVE)
                    .reason("Strong closure signal from client")
                    .confidence(resolveScore)
                    .build();
            }
        }

        if (resolveScore >= props.getResolutionSuggestThreshold()
            && (current.getIntent() == MessageIntent.CLOSURE || "POSITIVE".equals(current.getSentiment()))) {
            boolean clientConfirmed = !isAgent || lastClientMessageIsClosure(threadMessages);
            if (clientConfirmed) {
                return ThreadDecision.builder()
                    .action(TicketAction.SUGGEST_RESOLVE)
                    .reason("Likely resolved — client closure language")
                    .confidence(resolveScore)
                    .build();
            }
        }

        return ThreadDecision.builder()
            .action(TicketAction.NONE)
            .reason("Open ticket unchanged")
            .confidence(0.5)
            .build();
    }

    private boolean clientBurstSupport(List<Message> thread, int windowMinutes) {
        if (thread == null || thread.size() < props.getClientBurstCount()) return false;
        LocalDateTime since = LocalDateTime.now().minusMinutes(windowMinutes);
        long clientCount = thread.stream()
            .filter(m -> m.getSentAt() != null && m.getSentAt().isAfter(since))
            .filter(m -> !Boolean.TRUE.equals(m.getIsAgent()))
            .count();
        return clientCount >= props.getClientBurstCount();
    }

    private boolean lastClientMessageIsClosure(List<Message> thread) {
        if (thread == null) return false;
        return thread.stream()
            .filter(m -> !Boolean.TRUE.equals(m.getIsAgent()))
            .max(Comparator.comparing(Message::getSentAt))
            .map(m -> {
                AnalysisResult r = messageAnalyzer.analyze(m.getMessageBody(), false);
                return r.getIntent() == MessageIntent.CLOSURE || r.getResolutionSignalScore() >= 0.65;
            })
            .orElse(false);
    }

    private static String fmt(double v) {
        return String.format("%.2f", v);
    }
}
