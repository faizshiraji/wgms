package com.mimebd.wgms.service;

import com.mimebd.wgms.dto.*;
import com.mimebd.wgms.entity.*;
import com.mimebd.wgms.repository.*;
import com.mimebd.wgms.util.PhoneUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class PhonebookService {

    private final PhonebookContactRepository contactRepository;
    private final PhonebookGroupSightingRepository sightingRepository;
    private final AgentRepository agentRepository;
    private final GroupRepository groupRepository;
    private final MessageRepository messageRepository;
    private final TicketRepository ticketRepository;

    public void requireManager(Agent agent) {
        if (agent == null || !"manager".equalsIgnoreCase(agent.getRole())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Manager role required");
        }
    }

    public record SenderResolution(
        PhonebookContact contact,
        Agent agent,
        boolean internal,
        boolean agentMessage
    ) {}

    @Transactional(readOnly = true)
    public List<PhonebookContactDto> listAll(String typeFilter) {
        List<PhonebookContact> contacts;
        if (typeFilter == null || typeFilter.isBlank() || "ALL".equalsIgnoreCase(typeFilter)) {
            contacts = contactRepository.findAllByOrderByLastSeenAtDesc();
        } else {
            try {
                contacts = contactRepository.findByContactTypeOrderByLastSeenAtDesc(
                    ContactType.valueOf(typeFilter.toUpperCase(Locale.ROOT)));
            } catch (IllegalArgumentException e) {
                contacts = contactRepository.findAllByOrderByLastSeenAtDesc();
            }
        }
        return contacts.stream().map(this::toDtoWithGroups).collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public PhonebookContactDto getById(String id) {
        return contactRepository.findById(id)
            .map(this::toDtoWithGroups)
            .orElseThrow(() -> new IllegalArgumentException("Contact not found"));
    }

    @Transactional
    public PhonebookContactDto create(PhonebookUpsertRequest req) {
        if (req.getPhoneNumber() == null || req.getPhoneNumber().isBlank()) {
            throw new IllegalArgumentException("Phone number is required");
        }
        String normalized = PhoneUtil.normalizeE164(req.getPhoneNumber());
        String suffix = PhoneUtil.suffix(normalized);
        if (suffix.length() < 10) {
            throw new IllegalArgumentException("Enter a valid mobile number (10+ digits)");
        }
        contactRepository.findByPhoneSuffix(suffix).ifPresent(c -> {
            throw new IllegalArgumentException("Contact already exists for this number");
        });

        PhonebookContact contact = new PhonebookContact();
        contact.setPhoneNumber(normalized);
        contact.setPhoneSuffix(suffix);
        applyRequest(contact, req);
        contact.setAutoDiscovered(false);
        contact = contactRepository.save(contact);
        relinkMessagesForContact(contact);
        return toDtoWithGroups(contact);
    }

    @Transactional
    public PhonebookContactDto update(String id, PhonebookUpsertRequest req) {
        PhonebookContact contact = contactRepository.findById(id)
            .orElseThrow(() -> new IllegalArgumentException("Contact not found"));
        if (req.getPhoneNumber() != null && !req.getPhoneNumber().isBlank()) {
            String normalized = PhoneUtil.normalizeE164(req.getPhoneNumber());
            String suffix = PhoneUtil.suffix(normalized);
            if (!suffix.equals(contact.getPhoneSuffix())) {
                contactRepository.findByPhoneSuffix(suffix).ifPresent(other -> {
                    if (!other.getId().equals(id)) {
                        throw new IllegalArgumentException("Another contact already uses this number");
                    }
                });
                contact.setPhoneNumber(normalized);
                contact.setPhoneSuffix(suffix);
            }
        }
        applyRequest(contact, req);
        contact = contactRepository.save(contact);
        relinkMessagesForContact(contact);
        return toDtoWithGroups(contact);
    }

    @Transactional
    public void delete(String id) {
        contactRepository.deleteById(id);
    }

    @Transactional
    public PhonebookDiscoverResult discoverFromMessages() {
        List<String> senders = messageRepository.findDistinctSenderRaws();
        int created = 0, updated = 0, linked = 0;
        for (String senderRaw : senders) {
            String suffix = extractSuffix(senderRaw);
            if (suffix == null) continue;

            Optional<Agent> agent = matchAgent(senderRaw);
            Optional<PhonebookContact> existing = contactRepository.findByPhoneSuffix(suffix);

            if (existing.isPresent()) {
                PhonebookContact c = existing.get();
                boolean changed = mergeDiscovery(c, senderRaw, agent);
                if (changed) updated++;
            } else {
                PhonebookContact c = buildDiscovered(senderRaw, suffix, agent);
                contactRepository.save(c);
                created++;
                if (c.getAgent() != null) linked++;
            }
        }
        syncAllAgentsToPhonebook();
        return new PhonebookDiscoverResult(senders.size(), created, updated, linked);
    }

    @Transactional
    public int syncAllAgentsToPhonebook() {
        int count = 0;
        for (Agent agent : agentRepository.findByIsActiveTrue()) {
            if ("manager".equalsIgnoreCase(agent.getRole())) continue;
            if (agent.getPhoneNumber() == null || agent.getPhoneNumber().isBlank()) continue;
            syncFromAgent(agent);
            count++;
        }
        return count;
    }

    @Transactional
    public void syncFromAgent(Agent agent) {
        if (agent.getPhoneNumber() == null || agent.getPhoneNumber().isBlank()) return;
        String normalized = PhoneUtil.normalizeE164(agent.getPhoneNumber());
        String suffix = PhoneUtil.suffix(normalized);
        if (suffix.length() < 10) return;

        PhonebookContact contact = contactRepository.findByPhoneSuffix(suffix)
            .orElseGet(() -> {
                PhonebookContact c = new PhonebookContact();
                c.setPhoneSuffix(suffix);
                c.setPhoneNumber(normalized);
                c.setAutoDiscovered(false);
                return c;
            });

        contact.setPhoneNumber(normalized);
        contact.setPhoneSuffix(suffix);
        contact.setContactType(ContactType.AGENT);
        contact.setAgent(agent);
        if (contact.getDisplayName() == null || contact.getDisplayName().isBlank()) {
            contact.setDisplayName(agent.getName());
        }
        contact.applyInternalFlag();
        contactRepository.save(contact);
        messageRepository.linkMessagesToAgent(agent.getId(), suffix);
    }

    /** Resolve sender on ingest and record activity. */
    @Transactional
    public SenderResolution resolveForIngest(String senderRaw, String groupId, LocalDateTime sentAt) {
        String suffix = extractSuffix(senderRaw);
        if (suffix == null) {
            return new SenderResolution(null, null, false, false);
        }

        PhonebookContact contact = contactRepository.findByPhoneSuffix(suffix).orElse(null);
        Agent agent = matchAgent(senderRaw).orElse(null);

        if (contact == null && agent != null) {
            syncFromAgent(agent);
            contact = contactRepository.findByPhoneSuffix(suffix).orElse(null);
        }

        if (contact == null) {
            contact = buildDiscovered(senderRaw, suffix, Optional.ofNullable(agent));
            contact = contactRepository.save(contact);
        } else {
            touchContact(contact, senderRaw, sentAt);
            if (agent != null && contact.getAgent() == null) {
                contact.setAgent(agent);
                contact.setContactType(ContactType.AGENT);
                contact.applyInternalFlag();
                contactRepository.save(contact);
            }
        }

        recordGroupSighting(contact, groupId, sentAt);

        boolean internal = Boolean.TRUE.equals(contact.getIsInternal());
        boolean agentMsg = internal || agent != null;
        return new SenderResolution(contact, agent != null ? agent : contact.getAgent(), internal, agentMsg);
    }

    @Transactional(readOnly = true)
    public Optional<PhonebookContact> findBySenderRaw(String senderRaw) {
        String suffix = extractSuffix(senderRaw);
        if (suffix == null) return Optional.empty();
        return contactRepository.findByPhoneSuffix(suffix);
    }

    public void applyToMessage(Message msg, SenderResolution resolution) {
        if (resolution == null) return;
        if (resolution.agent() != null) {
            msg.setSender(resolution.agent());
            msg.setIsAgent(true);
        } else if (resolution.internal()) {
            msg.setIsAgent(true);
        }
        if (resolution.contact() != null && resolution.contact().getDisplayName() != null
            && (msg.getSenderRaw() == null || msg.getSenderRaw().matches("\\d+"))) {
            // keep sender_raw as phone; display name lives on contact
        }
    }

    private void applyRequest(PhonebookContact contact, PhonebookUpsertRequest req) {
        if (req.getDisplayName() != null) {
            contact.setDisplayName(req.getDisplayName().trim().isEmpty() ? null : req.getDisplayName().trim());
        }
        if (req.getContactType() != null) {
            contact.setContactType(req.getContactType());
        }
        if (req.getNotes() != null) {
            contact.setNotes(req.getNotes().trim().isEmpty() ? null : req.getNotes());
        }
        if (req.getAgentId() != null && !req.getAgentId().isBlank()) {
            Agent agent = agentRepository.findById(req.getAgentId())
                .orElseThrow(() -> new IllegalArgumentException("Agent not found"));
            contact.setAgent(agent);
            contact.setContactType(ContactType.AGENT);
            contact.setDisplayName(
                contact.getDisplayName() != null ? contact.getDisplayName() : agent.getName());
        } else if (req.getContactType() == ContactType.AGENT) {
            contact.setAgent(null);
        }
        contact.applyInternalFlag();
    }

    private void relinkMessagesForContact(PhonebookContact contact) {
        if (contact.getPhoneSuffix() == null) return;
        if (contact.getContactType() == ContactType.AGENT && contact.getAgent() != null) {
            messageRepository.linkMessagesToAgent(contact.getAgent().getId(), contact.getPhoneSuffix());
        } else if (Boolean.TRUE.equals(contact.getIsInternal())) {
            messageRepository.linkMessagesAsInternal(contact.getPhoneSuffix());
        }
    }

    private PhonebookContact buildDiscovered(String senderRaw, String suffix, Optional<Agent> agent) {
        PhonebookContact c = new PhonebookContact();
        c.setPhoneSuffix(suffix);
        c.setPhoneNumber(PhoneUtil.normalizeE164(senderRaw));
        c.setAutoDiscovered(true);
        c.setMessageCount(0);
        LocalDateTime now = LocalDateTime.now();
        c.setFirstSeenAt(now);
        c.setLastSeenAt(now);
        if (agent.isPresent()) {
            c.setAgent(agent.get());
            c.setContactType(ContactType.AGENT);
            c.setDisplayName(agent.get().getName());
        } else {
            c.setContactType(ContactType.UNKNOWN);
            c.setDisplayName(guessDisplayName(senderRaw));
        }
        c.applyInternalFlag();
        return c;
    }

    private boolean mergeDiscovery(PhonebookContact c, String senderRaw, Optional<Agent> agent) {
        boolean changed = false;
        touchContact(c, senderRaw, LocalDateTime.now());
        if (agent.isPresent() && c.getAgent() == null) {
            c.setAgent(agent.get());
            c.setContactType(ContactType.AGENT);
            c.setDisplayName(c.getDisplayName() != null ? c.getDisplayName() : agent.get().getName());
            changed = true;
        }
        if (changed) {
            c.applyInternalFlag();
            contactRepository.save(c);
            relinkMessagesForContact(c);
        } else {
            contactRepository.save(c);
        }
        return changed;
    }

    private void touchContact(PhonebookContact c, String senderRaw, LocalDateTime at) {
        if (c.getFirstSeenAt() == null) c.setFirstSeenAt(at);
        c.setLastSeenAt(at);
        c.setMessageCount((c.getMessageCount() != null ? c.getMessageCount() : 0) + 1);
        if (c.getDisplayName() == null || c.getDisplayName().isBlank()) {
            c.setDisplayName(guessDisplayName(senderRaw));
        }
    }

    private void recordGroupSighting(PhonebookContact contact, String groupId, LocalDateTime at) {
        if (groupId == null) return;
        groupRepository.findById(groupId).ifPresent(group -> {
            PhonebookGroupSighting sighting = sightingRepository
                .findByContact_IdAndGroup_Id(contact.getId(), groupId)
                .orElseGet(() -> {
                    PhonebookGroupSighting s = new PhonebookGroupSighting();
                    s.setContact(contact);
                    s.setGroup(group);
                    s.setMessageCount(0);
                    return s;
                });
            sighting.setMessageCount(sighting.getMessageCount() + 1);
            sighting.setLastSeenAt(at);
            sightingRepository.save(sighting);
        });
    }

    private PhonebookContactDto toDtoWithGroups(PhonebookContact contact) {
        PhonebookContactDto dto = PhonebookContactDto.from(contact);
        List<PhonebookGroupSighting> sightings = sightingRepository.findByContactIdWithGroup(contact.getId());
        dto.setGroups(sightings.stream().map(s -> {
            PhonebookContactDto.GroupSightingDto g = new PhonebookContactDto.GroupSightingDto();
            g.setGroupId(s.getGroup().getId());
            g.setGroupName(s.getGroup().getName());
            g.setMessageCount(s.getMessageCount());
            g.setLastSeenAt(s.getLastSeenAt());
            return g;
        }).collect(Collectors.toList()));
        return dto;
    }

    private Optional<Agent> matchAgent(String senderRaw) {
        return agentRepository.findByIsActiveTrue().stream()
            .filter(a -> !"manager".equalsIgnoreCase(a.getRole()))
            .filter(a -> a.getPhoneNumber() != null && PhoneUtil.matches(senderRaw, a.getPhoneNumber()))
            .findFirst();
    }

    private String extractSuffix(String senderRaw) {
        String digits = PhoneUtil.waParticipantDigits(senderRaw);
        if (digits.length() < 10) return null;
        return PhoneUtil.suffix(digits);
    }

    private String guessDisplayName(String senderRaw) {
        String d = PhoneUtil.waParticipantDigits(senderRaw);
        if (PhoneUtil.isLikelyPhone(senderRaw)) {
            return PhoneUtil.formatDisplayPhone(senderRaw);
        }
        return senderRaw != null ? senderRaw : "Unknown";
    }

    /** Best id to store on tickets — prefer normalized phone digits when known. */
    @Transactional(readOnly = true)
    public String canonicalClientId(String senderRaw, String sourceMessageId) {
        ClientDisplayInfo info = resolveClientDisplay(senderRaw, sourceMessageId);
        if (PhoneUtil.isLikelyPhone(senderRaw) || PhoneUtil.isLikelyPhone(info.getRawIdentifier())) {
            String d = PhoneUtil.waParticipantDigits(
                sourceMessageId != null
                    ? messageRepository.findById(sourceMessageId).map(Message::getSenderRaw).orElse(senderRaw)
                    : senderRaw);
            if (PhoneUtil.isLikelyPhone(d)) {
                return d;
            }
        }
        return senderRaw != null ? senderRaw : "Unknown";
    }

    @Transactional(readOnly = true)
    public ClientDisplayInfo resolveClientDisplay(String identifier, String sourceMessageId) {
        String raw = identifier != null ? identifier : "Unknown";

        if (sourceMessageId != null) {
            raw = messageRepository.findById(sourceMessageId)
                .map(Message::getSenderRaw)
                .filter(s -> s != null && !s.isBlank())
                .orElse(raw);
        }

        ClientDisplayInfo info = new ClientDisplayInfo();
        info.setRawIdentifier(identifier);
        info.setWhatsAppLid(PhoneUtil.isWhatsAppLid(raw));

        String displayNumber = PhoneUtil.formatDisplayNumber(raw);
        String phone = PhoneUtil.formatDisplayPhone(raw);
        info.setPhoneNumber(displayNumber);

        String lookupDigits = phone != null ? PhoneUtil.suffix(phone) : PhoneUtil.suffix(raw);
        if (lookupDigits.length() >= 10) {
            contactRepository.findByPhoneSuffix(lookupDigits).ifPresent(c -> {
                info.setDisplayName(c.getDisplayName());
            });
        }

        info.setLabel(buildLabel(info.getDisplayName(), displayNumber));
        return info;
    }

    public void enrichTicketDto(TicketDto dto) {
        if (dto == null) return;
        ClientDisplayInfo info = resolveClientDisplay(dto.getClientIdentifier(), dto.getSourceMessageId());
        dto.setClientPhone(info.getPhoneNumber());
        dto.setClientDisplayName(info.getDisplayName());
        dto.setClientLabel(info.getLabel());
        dto.setClientWhatsAppLid(info.isWhatsAppLid());
    }

    public void enrichMessageDto(MessageDto dto) {
        if (dto == null || dto.getSenderRaw() == null) return;
        ClientDisplayInfo info = resolveClientDisplay(dto.getSenderRaw(), null);
        dto.setSenderPhone(info.getPhoneNumber());
        dto.setSenderLabel(info.getLabel());
        if (info.getDisplayName() != null) {
            dto.setSenderDisplayName(info.getDisplayName());
        }
    }

    @Transactional
    public int relabelTicketsFromSourceMessages() {
        int count = 0;
        for (Ticket t : ticketRepository.findAll()) {
            String canonical = canonicalClientId(t.getClientIdentifier(), t.getSourceMessageId());
            if (canonical != null && !canonical.equals(t.getClientIdentifier())) {
                t.setClientIdentifier(canonical);
                ticketRepository.save(t);
                count++;
            }
        }
        return count;
    }

    @Transactional
    public void rewriteTicketsClientId(String oldIdentifier, String newIdentifier) {
        if (oldIdentifier == null || newIdentifier == null || oldIdentifier.equals(newIdentifier)) {
            return;
        }
        int updated = ticketRepository.updateClientIdentifier(oldIdentifier, newIdentifier);
        if (updated > 0) {
            log.info("Updated {} ticket(s) client id {} -> {}", updated, oldIdentifier, newIdentifier);
        }
    }

    private String buildLabel(String name, String displayNumber) {
        if (name != null && !name.isBlank() && displayNumber != null) {
            return name.trim() + " · " + displayNumber;
        }
        if (displayNumber != null) {
            return displayNumber;
        }
        return "Unknown";
    }
}
