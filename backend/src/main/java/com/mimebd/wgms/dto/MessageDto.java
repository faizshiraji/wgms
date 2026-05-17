package com.mimebd.wgms.dto;

import com.mimebd.wgms.entity.Message;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Data
public class MessageDto {
    private String id;
    private String groupId;
    private String groupName;
    private String senderRaw;
    private Boolean isAgent;
    private String messageBody;
    private LocalDateTime sentAt;
    private String sentiment;
    private String category;
    private Boolean watched;
    private String senderDisplayName;
    private String senderContactType;
    private String senderPhone;
    private String senderLabel;
    private Boolean hasMedia;
    private String mediaType;
    private String mediaMime;
    private String mediaFilename;
    private List<ReactionDto> reactions;

    public static MessageDto from(Message m, String groupId) {
        MessageDto dto = new MessageDto();
        dto.setId(m.getId());
        dto.setGroupId(groupId);
        if (m.getGroup() != null) {
            dto.setGroupName(m.getGroup().getName());
        }
        dto.setSenderRaw(m.getSenderRaw());
        dto.setIsAgent(m.getIsAgent());
        dto.setMessageBody(m.getMessageBody());
        dto.setSentAt(m.getSentAt());
        dto.setSentiment(m.getSentiment());
        dto.setCategory(m.getCategory());
        dto.setHasMedia(Boolean.TRUE.equals(m.getHasMedia()));
        dto.setMediaType(m.getMediaType());
        dto.setMediaMime(m.getMediaMime());
        dto.setMediaFilename(m.getMediaFilename());
        return dto;
    }
}
