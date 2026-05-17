package com.mimebd.wgms.entity;

public enum ContactType {
    AGENT,
    INTERNAL,
    CLIENT,
    UNKNOWN;

    public boolean isInternalByDefault() {
        return this == AGENT || this == INTERNAL;
    }
}
