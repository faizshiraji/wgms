package com.mimebd.wgms.nlp;

import lombok.Builder;
import lombok.Value;

@Value
@Builder
public class AnalysisResult {
    MessageIntent intent;
    int urgency;
    double ticketWorthyScore;
    double resolutionSignalScore;
    String sentiment;
    String category;
    String modelVersion;
}
