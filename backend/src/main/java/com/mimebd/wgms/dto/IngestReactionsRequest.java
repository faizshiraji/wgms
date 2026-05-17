package com.mimebd.wgms.dto;

import lombok.Data;

import java.util.List;

@Data
public class IngestReactionsRequest {
    private List<IngestReactionDto> reactions;
}
