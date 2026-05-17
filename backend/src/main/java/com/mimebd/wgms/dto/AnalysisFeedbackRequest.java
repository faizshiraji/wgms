package com.mimebd.wgms.dto;

import lombok.Data;

@Data
public class AnalysisFeedbackRequest {
    private String feedbackType;
    private String comment;
    private String messageId;
}
