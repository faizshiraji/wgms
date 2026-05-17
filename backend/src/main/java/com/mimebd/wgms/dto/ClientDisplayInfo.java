package com.mimebd.wgms.dto;

import lombok.Data;

@Data
public class ClientDisplayInfo {
    private String rawIdentifier;
    private String phoneNumber;
    private String displayName;
    /** Primary line for UI, e.g. "Rahim · +8801711000001" */
    private String label;
    private boolean whatsAppLid;

    public static ClientDisplayInfo of(String label) {
        ClientDisplayInfo info = new ClientDisplayInfo();
        info.setLabel(label);
        return info;
    }
}
