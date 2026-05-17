package com.mimebd.wgms.service;

import com.mimebd.wgms.dto.GroupCardDto;
import com.mimebd.wgms.dto.GroupCreateRequest;
import com.mimebd.wgms.dto.GroupUpdateRequest;
import com.mimebd.wgms.dto.MonitoredGroupDto;
import com.mimebd.wgms.dto.SyncCompleteRequest;
import com.mimebd.wgms.dto.WatchNumberDto;
import com.mimebd.wgms.entity.Group;
import com.mimebd.wgms.entity.GroupWatchNumber;
import com.mimebd.wgms.repository.GroupRepository;
import com.mimebd.wgms.repository.GroupWatchNumberRepository;
import com.mimebd.wgms.repository.MessageRepository;
import com.mimebd.wgms.repository.TicketRepository;
import com.mimebd.wgms.util.PhoneUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class GroupConfigService {

    private static final Set<String> DEMO_WA_IDS = Set.of(
        "wa_grp_001", "wa_grp_002", "wa_grp_003", "wa_grp_004"
    );

    private final GroupRepository groupRepository;
    private final GroupWatchNumberRepository watchNumberRepository;
    private final MessageRepository messageRepository;
    private final ReactionIngestService reactionIngestService;
    private final TicketRepository ticketRepository;
    private final PhonebookService phonebookService;

    public List<Group> listAll() {
        return groupRepository.findAll();
    }

    public List<Group> listActive() {
        return groupRepository.findByIsActiveTrue();
    }

    /** User-configured monitoring cards (linked to a real WhatsApp group). */
    public List<GroupCardDto> listConfiguredCards() {
        return groupRepository.findAll().stream()
            .filter(this::isConfiguredCard)
            .map(this::toCardDto)
            .collect(Collectors.toList());
    }

    public List<MonitoredGroupDto> listMonitoredForBridge() {
        return groupRepository.findByMonitorEnabledTrueAndWaGroupIdIsNotNull().stream()
            .filter(g -> g.getWaGroupId() != null && !DEMO_WA_IDS.contains(g.getWaGroupId()))
            .map(g -> new MonitoredGroupDto(g.getId(), g.getName(), g.getWaGroupId(), g.getLastSyncedAt()))
            .toList();
    }

    public GroupCardDto getCard(String id) {
        Group group = groupRepository.findById(id)
            .orElseThrow(() -> new IllegalArgumentException("Group not found: " + id));
        return toCardDto(group);
    }

    @Transactional(readOnly = true)
    public Page<com.mimebd.wgms.dto.MessageDto> getGroupMessages(String groupId, Pageable pageable) {
        List<String> watchPhones = watchNumberRepository.findByGroup_IdOrderByCreatedAtAsc(groupId).stream()
            .map(GroupWatchNumber::getPhoneNumber)
            .toList();
        Page<com.mimebd.wgms.dto.MessageDto> page = messageRepository.findByGroup_IdOrderBySentAtDesc(groupId, pageable)
            .map(m -> {
                com.mimebd.wgms.dto.MessageDto dto = com.mimebd.wgms.dto.MessageDto.from(m, groupId);
                dto.setWatched(matchesAnyWatch(m.getSenderRaw(), watchPhones));
                phonebookService.enrichMessageDto(dto);
                return dto;
            });
        reactionIngestService.enrichMessageReactions(page.getContent(), groupId);
        return page;
    }

    private boolean matchesAnyWatch(String senderRaw, List<String> watchPhones) {
        if (watchPhones.isEmpty()) return false;
        return watchPhones.stream().anyMatch(p -> PhoneUtil.matches(senderRaw, p));
    }

    public Group create(GroupCreateRequest req) {
        if (req.getName() == null || req.getName().isBlank()) {
            throw new IllegalArgumentException("Card name is required");
        }
        if (req.getWaGroupId() == null || req.getWaGroupId().isBlank()) {
            throw new IllegalArgumentException("Select a WhatsApp group to map");
        }
        if (DEMO_WA_IDS.contains(req.getWaGroupId())) {
            throw new IllegalArgumentException("Select a real WhatsApp group from the list");
        }
        groupRepository.findByWaGroupId(req.getWaGroupId()).ifPresent(existing -> {
            throw new IllegalArgumentException("This WhatsApp group is already mapped to: " + existing.getName());
        });

        Group group = new Group();
        group.setName(req.getName().trim());
        group.setWaGroupId(req.getWaGroupId());
        group.setIsActive(true);
        group.setMonitorEnabled(req.getMonitorEnabled() == null || req.getMonitorEnabled());
        group = groupRepository.save(group);
        saveWatchNumbers(group, req.getWatchPhoneNumbers());
        return group;
    }

    public Group create(Group group) {
        if (group.getName() == null || group.getName().isBlank()) {
            throw new IllegalArgumentException("Group name is required");
        }
        if (group.getMonitorEnabled() == null) group.setMonitorEnabled(false);
        if (group.getIsActive() == null) group.setIsActive(true);
        return groupRepository.save(group);
    }

    public Group update(String id, GroupUpdateRequest req) {
        Group group = groupRepository.findById(id)
            .orElseThrow(() -> new IllegalArgumentException("Group not found: " + id));
        if (req.getName() != null) group.setName(req.getName());
        if (req.getWaGroupId() != null) {
            String waId = req.getWaGroupId().isBlank() ? null : req.getWaGroupId();
            if (waId != null && DEMO_WA_IDS.contains(waId)) {
                throw new IllegalArgumentException("Select a real WhatsApp group from the list");
            }
            if (waId != null) {
                groupRepository.findByWaGroupId(waId).ifPresent(existing -> {
                    if (!existing.getId().equals(id)) {
                        throw new IllegalArgumentException("WhatsApp group already mapped to: " + existing.getName());
                    }
                });
            }
            group.setWaGroupId(waId);
        }
        if (req.getIsActive() != null) group.setIsActive(req.getIsActive());
        if (req.getMonitorEnabled() != null) {
            if (req.getMonitorEnabled() && (group.getWaGroupId() == null || group.getWaGroupId().isBlank())) {
                throw new IllegalArgumentException("Link a WhatsApp group before enabling monitoring");
            }
            group.setMonitorEnabled(req.getMonitorEnabled());
        }
        group = groupRepository.save(group);
        if (req.getWatchPhoneNumbers() != null) {
            saveWatchNumbers(group, req.getWatchPhoneNumbers());
        }
        return group;
    }

    public void delete(String id) {
        Group group = groupRepository.findById(id)
            .orElseThrow(() -> new IllegalArgumentException("Group not found: " + id));
        group.setIsActive(false);
        group.setMonitorEnabled(false);
        groupRepository.save(group);
        watchNumberRepository.deleteByGroup_Id(id);
    }

    /** Turn off monitoring when WhatsApp link was cleared. */
    @Transactional
    public void sanitizeMonitoringFlags() {
        groupRepository.findAll().forEach(g -> {
            if (Boolean.TRUE.equals(g.getMonitorEnabled())
                && (g.getWaGroupId() == null || g.getWaGroupId().isBlank()
                    || DEMO_WA_IDS.contains(g.getWaGroupId()))) {
                g.setMonitorEnabled(false);
                groupRepository.save(g);
            }
        });
    }

    @Transactional
    public void applySyncComplete(SyncCompleteRequest request) {
        if (request == null || request.getGroups() == null) return;
        for (SyncCompleteRequest.GroupSyncUpdate update : request.getGroups()) {
            groupRepository.findById(update.getGroupId()).ifPresent(g -> {
                g.setLastSyncedAt(update.getLastSyncedAt());
                groupRepository.save(g);
            });
        }
    }

    private boolean isConfiguredCard(Group g) {
        if (!Boolean.TRUE.equals(g.getIsActive())) return false;
        if (g.getWaGroupId() == null || g.getWaGroupId().isBlank()) return false;
        return !DEMO_WA_IDS.contains(g.getWaGroupId());
    }

    private GroupCardDto toCardDto(Group g) {
        GroupCardDto dto = new GroupCardDto();
        dto.setId(g.getId());
        dto.setName(g.getName());
        dto.setWaGroupId(g.getWaGroupId());
        dto.setWaGroupName(g.getName());
        dto.setMonitorEnabled(g.getMonitorEnabled());
        dto.setIsActive(g.getIsActive());
        dto.setLastSyncedAt(g.getLastSyncedAt());
        dto.setCreatedAt(g.getCreatedAt());
        dto.setMessageCount(messageRepository.countByGroup_Id(g.getId()));
        dto.setOpenTicketCount(ticketRepository.countOpenByGroupId(g.getId()));
        dto.setWatchNumbers(watchNumberRepository.findByGroup_IdOrderByCreatedAtAsc(g.getId()).stream()
            .map(WatchNumberDto::from)
            .toList());
        return dto;
    }

    private void saveWatchNumbers(Group group, List<String> rawNumbers) {
        watchNumberRepository.deleteByGroup_Id(group.getId());
        if (rawNumbers == null || rawNumbers.isEmpty()) return;
        for (String raw : rawNumbers) {
            if (raw == null || raw.isBlank()) continue;
            String normalized = PhoneUtil.normalizeE164(raw.trim());
            if (normalized == null || normalized.isBlank()) continue;
            GroupWatchNumber w = new GroupWatchNumber();
            w.setGroup(group);
            w.setPhoneNumber(normalized);
            watchNumberRepository.save(w);
        }
    }
}
