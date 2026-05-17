package com.mimebd.wgms.service;

import com.mimebd.wgms.dto.TicketDto;
import com.mimebd.wgms.dto.TicketUpdateRequest;
import com.mimebd.wgms.entity.Ticket;
import com.mimebd.wgms.repository.AgentRepository;
import com.mimebd.wgms.repository.TicketRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class TicketService {
    private final TicketRepository ticketRepository;
    private final AgentRepository agentRepository;
    private final PhonebookService phonebookService;

    @Transactional(readOnly = true)
    public Page<TicketDto> getAll(String status, String groupId, String agentId, Pageable pageable) {
        Page<Ticket> page;
        if (agentId != null && !agentId.isBlank()) {
            if (status != null && !status.isBlank()) {
                page = ticketRepository.findByAssignedAgentIdAndStatusWithDetails(agentId, status, pageable);
            } else {
                page = ticketRepository.findByAssignedAgentIdWithDetails(agentId, pageable);
            }
        } else if (status != null && !status.isBlank()) {
            page = ticketRepository.findByStatusWithDetails(status, pageable);
        } else if (groupId != null && !groupId.isBlank()) {
            page = ticketRepository.findByGroupIdWithDetails(groupId, pageable);
        } else {
            page = ticketRepository.findAllWithDetails(pageable);
        }
        return page.map(this::toEnrichedDto);
    }

    @Transactional(readOnly = true)
    public TicketDto getById(String id) {
        return ticketRepository.findByIdWithDetails(id)
            .map(this::toEnrichedDto)
            .orElseThrow(() -> new RuntimeException("Ticket not found: " + id));
    }

    @Transactional
    public TicketDto update(String id, TicketUpdateRequest req) {
        Ticket ticket = ticketRepository.findByIdWithDetails(id)
            .orElseThrow(() -> new RuntimeException("Ticket not found: " + id));
        if (req.getStatus() != null) {
            ticket.setStatus(req.getStatus());
            if ("RESOLVED".equals(req.getStatus())) {
                ticket.setResolvedAt(LocalDateTime.now());
                ticket.setSuggestResolve(false);
            }
        }
        if (req.getPriority() != null) ticket.setPriority(req.getPriority());
        if (req.getAssignedAgentId() != null) {
            agentRepository.findById(req.getAssignedAgentId()).ifPresent(ticket::setAssignedAgent);
        }
        Ticket saved = ticketRepository.save(ticket);
        return ticketRepository.findByIdWithDetails(saved.getId())
            .map(this::toEnrichedDto)
            .orElseGet(() -> toEnrichedDto(saved));
    }

    private TicketDto toEnrichedDto(Ticket ticket) {
        TicketDto dto = TicketDto.from(ticket);
        phonebookService.enrichTicketDto(dto);
        return dto;
    }
}
