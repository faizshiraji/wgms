package com.mimebd.wgms.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class IngestBatchResponse {
    private int ingested;
    private int skipped;
    private int ticketsCreated;
}
