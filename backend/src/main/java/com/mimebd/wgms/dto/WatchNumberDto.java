package com.mimebd.wgms.dto;

import com.mimebd.wgms.entity.GroupWatchNumber;
import lombok.Data;

@Data
public class WatchNumberDto {
    private String id;
    private String phoneNumber;
    private String label;

    public static WatchNumberDto from(GroupWatchNumber w) {
        WatchNumberDto dto = new WatchNumberDto();
        dto.setId(w.getId());
        dto.setPhoneNumber(w.getPhoneNumber());
        dto.setLabel(w.getLabel());
        return dto;
    }
}
