package com.mimebd.wgms.util;

public final class PhoneUtil {

    private PhoneUtil() {}

    public static String digitsOnly(String value) {
        if (value == null) return "";
        return value.replaceAll("\\D", "");
    }

    /** Last 10 digits — matches WhatsApp JIDs like 8801711000001@c.us */
    public static String suffix(String phone) {
        String d = digitsOnly(phone);
        if (d.length() <= 10) return d;
        return d.substring(d.length() - 10);
    }

    public static String waParticipantDigits(String senderRaw) {
        if (senderRaw == null) return "";
        String base = senderRaw.contains("@") ? senderRaw.substring(0, senderRaw.indexOf('@')) : senderRaw;
        return digitsOnly(base);
    }

    public static boolean matches(String senderRaw, String agentPhone) {
        String a = suffix(agentPhone);
        String s = waParticipantDigits(senderRaw);
        if (a.isEmpty() || s.isEmpty()) return false;
        if (s.length() < 10) return false; // skip WhatsApp internal LID ids
        return s.equals(a) || s.endsWith(a) || a.endsWith(s);
    }

    public static String normalizeE164(String phone) {
        String d = digitsOnly(phone);
        if (d.isEmpty()) return phone;
        if (d.startsWith("880")) return "+" + d;
        if (d.length() == 10) return "+880" + d;
        if (d.length() == 11 && d.startsWith("0")) return "+880" + d.substring(1);
        return "+" + d;
    }

    /**
     * True for a real mobile JID (e.g. 8801711000001@c.us), not WhatsApp internal @lid.
     * Used for ticket/NLP logic — not for UI display.
     */
    public static boolean isLikelyPhone(String senderRaw) {
        if (senderRaw == null) return false;
        String lower = senderRaw.toLowerCase();
        if (lower.contains("@lid")) return false;
        String d = waParticipantDigits(senderRaw);
        if (d.length() < 10 || d.length() > 13) return false;
        if (d.startsWith("880") && d.length() >= 12) return true;
        if (d.length() == 10) return true;
        if (d.length() == 11 && d.startsWith("0")) return true;
        return false;
    }

    public static boolean isWhatsAppLid(String senderRaw) {
        if (senderRaw == null) return false;
        if (senderRaw.toLowerCase().contains("@lid")) return true;
        String d = waParticipantDigits(senderRaw);
        return d.length() > 13;
    }

    /** Format any stored sender id for UI (phone or numeric id). */
    public static String formatDisplayNumber(String senderRaw) {
        if (senderRaw == null || senderRaw.isBlank()) return null;
        String d = waParticipantDigits(senderRaw);
        if (d.length() < 10) return senderRaw.trim();
        if (d.startsWith("880") && d.length() >= 12 && d.length() <= 13) {
            return "+" + d;
        }
        if (d.length() == 10) {
            return "+880" + d;
        }
        if (d.length() == 11 && d.startsWith("0")) {
            return "+880" + d.substring(1);
        }
        if (d.length() >= 10 && d.length() <= 15) {
            return "+" + d;
        }
        return senderRaw.trim();
    }

    public static String formatDisplayPhone(String senderRaw) {
        if (!isLikelyPhone(senderRaw)) return null;
        return formatDisplayNumber(senderRaw);
    }
}
