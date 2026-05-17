package com.mimebd.wgms.nlp;

import lombok.Builder;
import lombok.Value;

@Value
@Builder
public class ThreadDecision {
    TicketAction action;
    String reason;
    double confidence;
}
