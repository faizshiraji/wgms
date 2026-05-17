package com.mimebd.wgms.dto;

import lombok.Data;

import java.util.List;

@Data
public class IngestBatchRequest {
    private List<IngestMessageDto> messages;
}
