package com.mimebd.wgms.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class PhonebookDiscoverResult {
    private int scanned;
    private int created;
    private int updated;
    private int linkedAgents;
}
