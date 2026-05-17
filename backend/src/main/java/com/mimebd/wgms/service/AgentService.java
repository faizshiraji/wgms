package com.mimebd.wgms.service;

import com.mimebd.wgms.dto.*;
import com.mimebd.wgms.entity.Agent;
import com.mimebd.wgms.entity.AgentGroupAssignment;
import com.mimebd.wgms.entity.Group;
import com.mimebd.wgms.entity.Message;
import com.mimebd.wgms.repository.AgentGroupAssignmentRepository;
import com.mimebd.wgms.repository.AgentRepository;
import com.mimebd.wgms.repository.GroupRepository;
import com.mimebd.wgms.repository.MessageRepository;
import com.mimebd.wgms.repository.TicketRepository;
import com.mimebd.wgms.util.PhoneUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AgentService {

    private static final int ONLINE_WINDOW_MINUTES = 30;
    private static final List<String> TITLE_SUGGESTIONS = List.of(
        "Technical Support", "Billing", "Sales", "Customer Success"
    );

    private final AgentRepository agentRepository;
    private final AgentGroupAssignmentRepository assignmentRepository;
    private final GroupRepository groupRepository;
    private final TicketRepository ticketRepository;
    private final MessageRepository messageRepository;
    private final PhonebookService phonebookService;

    @Transactional(readOnly = true)
    public AgentsOverviewDto getOverview() {
        List<Agent> agents = agentRepository.findByIsActiveTrueAndRoleNot("manager");
        List<AgentCardDto> cards = agents.stream().map(this::buildCard).collect(Collectors.toList());

        int online = (int) cards.stream().filter(AgentCardDto::isOnline).count();
        double avgResp = cards.stream()
            .map(AgentCardDto::getAvgResponseMins)
            .filter(Objects::nonNull)
            .mapToDouble(Double::doubleValue)
            .average()
            .orElse(0);
        double avgRate = cards.stream()
            .mapToDouble(AgentCardDto::getResolutionRate)
            .average()
            .orElse(0);

        AgentSummaryDto summary = new AgentSummaryDto(
            agents.size(),
            online,
            avgResp > 0 ? Math.round(avgResp * 10) / 10.0 : null,
            Math.round(avgRate * 10) / 10.0
        );
        return new AgentsOverviewDto(summary, cards);
    }

    @Transactional(readOnly = true)
    public List<AgentLeaderboardDto> getLeaderboard() {
        List<Agent> agents = agentRepository.findByIsActiveTrueAndRoleNot("manager");
        List<AgentLeaderboardDto> board = agents.stream().map(a -> {
            AgentCardDto card = buildCard(a);
            List<String> groupIds = assignmentRepository.findGroupIdsByAgentId(a.getId());
            long total = groupIds.isEmpty() ? 0 : ticketRepository.countByGroupIdIn(groupIds);
            long resolved = groupIds.isEmpty() ? 0 : ticketRepository.countByGroupIdInAndStatus(groupIds, "RESOLVED");
            AgentLeaderboardDto row = new AgentLeaderboardDto();
            row.setAgentId(a.getId());
            row.setAgentName(a.getName());
            row.setTotalTickets(total);
            row.setResolvedTickets(resolved);
            row.setAvgResponseMins(card.getAvgResponseMins());
            row.setResolutionRate(card.getResolutionRate());
            return row;
        }).sorted(Comparator.comparingDouble(AgentLeaderboardDto::getResolutionRate).reversed())
          .collect(Collectors.toList());

        for (int i = 0; i < board.size(); i++) {
            board.get(i).setRank(i + 1);
        }
        return board;
    }

    @Transactional
    public Page<MessageDto> getAgentMessages(String agentId, int page, int size) {
        Agent agent = agentRepository.findById(agentId)
            .orElseThrow(() -> new RuntimeException("Agent not found"));
        linkExistingMessages(agent);
        String suffix = PhoneUtil.suffix(agent.getPhoneNumber());
        List<String> groupIds = resolveAgentGroupIds(agent.getId(), suffix);

        Page<Message> pageResult;
        if (!groupIds.isEmpty()) {
            pageResult = messageRepository.findByGroupIdInOrderBySentAtDesc(groupIds, PageRequest.of(page, size));
        } else {
            pageResult = messageRepository.findByAgentIdentity(agentId, suffix, PageRequest.of(page, size));
        }
        return pageResult.map(m -> {
            MessageDto dto = MessageDto.from(m, m.getGroup() != null ? m.getGroup().getId() : null);
            phonebookService.enrichMessageDto(dto);
            return dto;
        });
    }

    private List<String> resolveAgentGroupIds(String agentId, String phoneSuffix) {
        List<String> groupIds = new ArrayList<>(assignmentRepository.findGroupIdsByAgentId(agentId));
        if (groupIds.isEmpty()) {
            groupIds.addAll(messageRepository.findDistinctGroupIdsByAgentActivity(agentId, phoneSuffix));
        }
        return groupIds;
    }

    @Transactional(readOnly = true)
    public AgentFormOptionsDto getFormOptions() {
        List<GroupOptionDto> groups = groupRepository.findByIsActiveTrue().stream()
            .filter(g -> Boolean.TRUE.equals(g.getMonitorEnabled()))
            .map(g -> new GroupOptionDto(g.getId(), g.getName()))
            .sorted(Comparator.comparing(GroupOptionDto::getName))
            .collect(Collectors.toList());
        return new AgentFormOptionsDto(groups, TITLE_SUGGESTIONS);
    }

    @Transactional
    public AgentCardDto createAgent(CreateAgentRequest req, Agent currentUser) {
        Agent actor = resolveCurrentAgent(currentUser);
        if (!"manager".equalsIgnoreCase(actor.getRole())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                "Only managers can create agents. Log in as admin (not an agent account).");
        }
        if (req.getName() == null || req.getName().isBlank()) {
            throw new IllegalArgumentException("Agent name is required");
        }
        if (req.getPhoneNumber() == null || req.getPhoneNumber().isBlank()) {
            throw new IllegalArgumentException("Mobile number is required to map WhatsApp group members");
        }

        String normalizedPhone = PhoneUtil.normalizeE164(req.getPhoneNumber());
        if (agentRepository.existsByPhoneNumber(normalizedPhone)) {
            throw new IllegalArgumentException("An agent with this mobile number already exists");
        }

        Agent agent = new Agent();
        agent.setName(req.getName().trim());
        agent.setPhoneNumber(normalizedPhone);
        agent.setRole("agent");
        agent.setTitle(req.getTitle() != null && !req.getTitle().isBlank() ? req.getTitle().trim() : "Technical Support");
        agent.setIsActive(true);
        agent = agentRepository.save(agent);

        saveAssignments(agent.getId(), req.getGroupIds());
        phonebookService.syncFromAgent(agent);

        return buildCard(agent);
    }

    @Transactional
    public void deleteAgent(String agentId, Agent currentUser) {
        Agent actor = resolveCurrentAgent(currentUser);
        if (!"manager".equalsIgnoreCase(actor.getRole())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only managers can remove agents");
        }
        Agent agent = agentRepository.findById(agentId)
            .orElseThrow(() -> new IllegalArgumentException("Agent not found"));
        if ("manager".equalsIgnoreCase(agent.getRole())) {
            throw new IllegalArgumentException("Cannot remove manager accounts");
        }
        agent.setIsActive(false);
        agentRepository.save(agent);
        assignmentRepository.deleteByAgentId(agentId);
    }

    @Transactional
    public AgentCardDto relinkMessages(String agentId, Agent currentUser) {
        Agent actor = resolveCurrentAgent(currentUser);
        if (!"manager".equalsIgnoreCase(actor.getRole())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only managers can sync agent messages");
        }
        Agent agent = agentRepository.findById(agentId)
            .orElseThrow(() -> new IllegalArgumentException("Agent not found"));
        phonebookService.syncFromAgent(agent);
        return buildCard(agent);
    }

    private void saveAssignments(String agentId, List<String> groupIds) {
        assignmentRepository.deleteByAgentId(agentId);
        if (groupIds == null) return;
        for (String groupId : groupIds) {
            if (groupId == null || groupId.isBlank()) continue;
            groupRepository.findById(groupId).ifPresent(g -> {
                AgentGroupAssignment a = new AgentGroupAssignment(agentId, groupId);
                assignmentRepository.save(a);
            });
        }
    }

    /** Link historical WhatsApp messages where sender JID matches agent phone. */
    private void linkExistingMessages(Agent agent) {
        String suffix = PhoneUtil.suffix(agent.getPhoneNumber());
        messageRepository.linkMessagesToAgent(agent.getId(), suffix);
    }

    private AgentCardDto buildCard(Agent agent) {
        LocalDateTime startOfDay = LocalDate.now().atStartOfDay();
        LocalDateTime onlineSince = LocalDateTime.now().minusMinutes(ONLINE_WINDOW_MINUTES);
        String phoneSuffix = PhoneUtil.suffix(agent.getPhoneNumber());

        List<String> groupIds = resolveAgentGroupIds(agent.getId(), phoneSuffix);

        long messagesToday = messageRepository.countAgentMessagesToday(agent.getId(), phoneSuffix, startOfDay);
        if (messagesToday == 0 && !groupIds.isEmpty()) {
            long inGroups = messageRepository.countAgentMessagesInGroupsToday(
                agent.getId(), phoneSuffix, groupIds, startOfDay);
            if (inGroups > 0) {
                messagesToday = inGroups;
            } else {
                messagesToday = messageRepository.countByGroupIdInAndSentAtAfter(groupIds, startOfDay);
            }
        }
        long total = groupIds.isEmpty() ? 0 : ticketRepository.countByGroupIdIn(groupIds);
        long resolved = groupIds.isEmpty() ? 0 : ticketRepository.countByGroupIdInAndStatus(groupIds, "RESOLVED");
        long open = groupIds.isEmpty() ? 0 : ticketRepository.countOpenByGroupIdIn(groupIds);
        long resolvedToday = groupIds.isEmpty() ? 0 : ticketRepository.countResolvedTodayByGroupIdIn(groupIds, startOfDay);

        Double avgResp = groupIds.isEmpty() ? null : ticketRepository.avgResponseTimeByGroupIdIn(groupIds);
        if ((avgResp == null || avgResp == 0) && !groupIds.isEmpty()) {
            avgResp = computeMessageBasedAvgResponse(agent.getId(), phoneSuffix, groupIds, startOfDay.minusDays(30));
        }

        boolean online = messageRepository.countAgentMessagesByPhoneSince(agent.getId(), phoneSuffix, onlineSince) > 0
            || messageRepository.countBySender_IdAndSentAtAfter(agent.getId(), onlineSince) > 0;

        List<String> groupNames = assignmentRepository.findGroupNamesByAgentId(agent.getId());
        if (groupNames.isEmpty() && !groupIds.isEmpty()) {
            groupNames = groupIds.stream()
                .map(id -> groupRepository.findById(id).map(Group::getName).orElse(null))
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());
        }

        AgentCardDto dto = new AgentCardDto();
        dto.setId(agent.getId());
        dto.setName(agent.getName());
        dto.setRole(agent.getRole());
        dto.setTitle(agent.getTitle() != null ? agent.getTitle() : "Support Agent");
        dto.setPhoneNumber(agent.getPhoneNumber());
        dto.setOnline(online);
        dto.setAssignedGroups(groupNames.isEmpty() ? List.of() : groupNames);
        dto.setOpenTickets(open);
        dto.setResolvedToday(resolvedToday);
        dto.setMessagesToday(messagesToday);
        dto.setAvgResponseMins(avgResp != null && avgResp > 0 ? Math.round(avgResp * 10) / 10.0 : null);
        double resolutionRate = total > 0 ? Math.round((double) resolved / total * 1000) / 10.0 : 0;
        if (resolutionRate == 0 && messagesToday > 0) {
            resolutionRate = Math.min(100, messagesToday * 10);
        }
        dto.setResolutionRate(resolutionRate);
        return dto;
    }

    private Double computeMessageBasedAvgResponse(String agentId, String phoneSuffix, List<String> groupIds, LocalDateTime since) {
        if (groupIds.isEmpty()) return null;
        List<Message> clients = messageRepository.findClientMessagesInGroupsSince(groupIds, since);
        if (clients.isEmpty()) return null;

        List<Long> deltas = new ArrayList<>();
        for (Message client : clients) {
            if (client.getGroup() == null) continue;
            List<Message> replies = messageRepository.findFirstAgentReplyAfter(
                client.getGroup().getId(), agentId, phoneSuffix, client.getSentAt(), PageRequest.of(0, 1));
            if (!replies.isEmpty()) {
                long mins = ChronoUnit.MINUTES.between(client.getSentAt(), replies.get(0).getSentAt());
                if (mins >= 0 && mins < 24 * 60) deltas.add(mins);
            }
        }
        if (deltas.isEmpty()) return null;
        return deltas.stream().mapToLong(Long::longValue).average().orElse(0);
    }

    private Agent resolveCurrentAgent(Agent principal) {
        if (principal != null) return principal;
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof Agent agent) {
            return agent;
        }
        throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Not authenticated");
    }

    public Optional<Agent> findAgentBySenderRaw(String senderRaw) {
        return agentRepository.findByIsActiveTrue().stream()
            .filter(a -> !"manager".equalsIgnoreCase(a.getRole()))
            .filter(a -> PhoneUtil.matches(senderRaw, a.getPhoneNumber()))
            .findFirst();
    }
}
