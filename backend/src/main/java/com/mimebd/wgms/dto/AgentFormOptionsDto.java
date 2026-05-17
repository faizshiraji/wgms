package com.mimebd.wgms.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.List;

@Data
@AllArgsConstructor
public class AgentFormOptionsDto {
    private List<GroupOptionDto> groups;
    private List<String> titleSuggestions;
}
