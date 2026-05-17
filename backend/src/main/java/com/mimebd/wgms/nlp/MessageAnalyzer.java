package com.mimebd.wgms.nlp;

import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Plan A: weighted lexical + sentiment features (no LLM).
 * Scores are calibrated to behave like a linear classifier; retrain later from feedback labels.
 */
@Component
public class MessageAnalyzer {

    private static final Set<String> TICKET_KEYWORDS = Set.of(
        "not working", "down", "broken", "issue", "problem", "help", "error", "fail", "urgent",
        "slow", "cannot", "can't", "need", "support", "fix", "stuck", "waiting", "refund", "complaint",
        "unable", "doesn't work", "doesnt work", "not work", "asap"
    );

    private static final Set<String> CLOSURE_KEYWORDS = Set.of(
        "thanks", "thank you", "resolved", "fixed", "all good", "working now", "sorted",
        "ধন্যবাদ", "ঠিক আছে", "solved", "no issue", "all set", "done now"
    );

    private static final Set<String> GREETINGS = Set.of(
        "ok", "okay", "hi", "hello", "hey", "yes", "no", "good morning", "good night"
    );

    private static final Pattern QUESTION = Pattern.compile("\\?");

    public AnalysisResult analyze(String text, boolean isAgent) {
        if (text == null || text.isBlank()) {
            return AnalysisResult.builder()
                .intent(MessageIntent.UNKNOWN)
                .urgency(1)
                .ticketWorthyScore(0)
                .resolutionSignalScore(0)
                .sentiment("NEUTRAL")
                .category("GENERAL_QUERY")
                .modelVersion("plan-a-v1")
                .build();
        }

        String lower = text.toLowerCase(Locale.ROOT).trim();
        String sentiment = scoreSentiment(lower);
        String category = categorize(lower);
        MessageIntent intent = detectIntent(lower, isAgent, sentiment);
        int urgency = scoreUrgency(lower, sentiment, category);
        double ticketWorthy = scoreTicketWorthy(lower, sentiment, category, intent, isAgent);
        double resolutionSignal = scoreResolutionSignal(lower, sentiment, intent, isAgent);

        return AnalysisResult.builder()
            .intent(intent)
            .urgency(urgency)
            .ticketWorthyScore(clamp(ticketWorthy))
            .resolutionSignalScore(clamp(resolutionSignal))
            .sentiment(sentiment)
            .category(category)
            .modelVersion("plan-a-v1")
            .build();
    }

    private MessageIntent detectIntent(String lower, boolean isAgent, String sentiment) {
        if (CLOSURE_KEYWORDS.stream().anyMatch(lower::contains)) {
            return MessageIntent.CLOSURE;
        }
        if (isAgent && (lower.contains("please try") || lower.contains("fixed") || lower.contains("checking"))) {
            return MessageIntent.STATUS_UPDATE;
        }
        if (GREETINGS.contains(lower.replaceAll("[!.?]+$", "").trim()) && lower.length() < 20) {
            return MessageIntent.CHITCHAT;
        }
        if (TICKET_KEYWORDS.stream().anyMatch(lower::contains) || QUESTION.matcher(lower).find()) {
            return MessageIntent.SUPPORT_REQUEST;
        }
        if ("POSITIVE".equals(sentiment) && !isAgent) {
            return MessageIntent.CLOSURE;
        }
        if (lower.length() >= 20 && ("NEGATIVE".equals(sentiment) || "FRUSTRATED".equals(sentiment))) {
            return MessageIntent.SUPPORT_REQUEST;
        }
        return MessageIntent.UNKNOWN;
    }

    private double scoreTicketWorthy(String lower, String sentiment, String category, MessageIntent intent, boolean isAgent) {
        if (isAgent) return 0.05;
        if (intent == MessageIntent.CHITCHAT || intent == MessageIntent.CLOSURE) return 0.1;

        double score = 0.15;
        if (intent == MessageIntent.SUPPORT_REQUEST) score += 0.35;
        if (TICKET_KEYWORDS.stream().anyMatch(lower::contains)) score += 0.35;
        if ("NEGATIVE".equals(sentiment)) score += 0.2;
        if ("FRUSTRATED".equals(sentiment)) score += 0.35;
        if (!"GENERAL_QUERY".equals(category)) score += 0.15;
        if (QUESTION.matcher(lower).find()) score += 0.1;
        if (lower.length() >= 24) score += 0.08;
        if (GREETINGS.contains(lower.replaceAll("[!.?]+$", "").trim())) score -= 0.4;

        return score;
    }

    private double scoreResolutionSignal(String lower, String sentiment, MessageIntent intent, boolean isAgent) {
        if (intent == MessageIntent.CLOSURE) return 0.85;
        if (CLOSURE_KEYWORDS.stream().anyMatch(lower::contains) && "POSITIVE".equals(sentiment)) {
            return 0.8;
        }
        if (!isAgent && "POSITIVE".equals(sentiment) && lower.length() < 80) return 0.65;
        if (isAgent && (lower.contains("resolved") || lower.contains("closing") || lower.contains("fixed on our"))) {
            return 0.45;
        }
        return 0.1;
    }

    private int scoreUrgency(String lower, String sentiment, String category) {
        int u = 1;
        if ("FRUSTRATED".equals(sentiment)) u = 5;
        else if ("NEGATIVE".equals(sentiment)) u = 3;
        if ("ESCALATION".equals(category)) u = Math.max(u, 5);
        if (lower.contains("urgent") || lower.contains("asap") || lower.contains("emergency")) u = 5;
        else if (lower.contains("not working") || lower.contains("down")) u = Math.max(u, 4);
        return u;
    }

    static String scoreSentiment(String lower) {
        if (lower.matches(".*(terrible|horrible|worst|angry|furious|unacceptable).*")) return "FRUSTRATED";
        if (lower.matches(".*(bad|slow|broken|not working|disappointed|frustrated|fail|error).*")) return "NEGATIVE";
        if (lower.matches(".*(thanks|thank you|great|good|resolved|fixed|working).*")) return "POSITIVE";
        return "NEUTRAL";
    }

    static String categorize(String lower) {
        if (lower.contains("invoice") || lower.contains("bill") || lower.contains("payment") || lower.contains("refund")) {
            return "BILLING";
        }
        if (lower.contains("not working") || lower.contains("error") || lower.contains("down") || lower.contains("crash")) {
            return "TECHNICAL_ISSUE";
        }
        if (lower.contains("urgent") || lower.contains("asap") || lower.contains("escalate")) {
            return "ESCALATION";
        }
        if (lower.contains("complaint") || lower.contains("terrible")) {
            return "COMPLAINT";
        }
        return "GENERAL_QUERY";
    }

    private static double clamp(double v) {
        return Math.max(0, Math.min(1, v));
    }
}
