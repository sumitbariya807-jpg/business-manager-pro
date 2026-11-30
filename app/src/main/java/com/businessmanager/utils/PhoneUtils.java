package com.businessmanager.utils;

/** Builds call and WhatsApp links. Nothing is ever sent automatically. */
public final class PhoneUtils {

    private PhoneUtils() {
    }

    /**
     * Number in international format without "+", as wa.me expects.
     * "9876543210" -> "919876543210" (India assumed for 10-digit numbers),
     * "+919876543210" -> "919876543210". Returns null if it cannot be used.
     */
    public static String toWhatsAppNumber(String phone) {
        String p = CustomerValidator.normalisePhone(phone);
        if (p.startsWith("+")) p = p.substring(1);
        if (p.startsWith("0") && p.length() == 11) p = p.substring(1);
        if (!p.matches("\\d{10,13}")) return null;
        return p.length() == 10 ? "91" + p : p;
    }

    /** https://wa.me/919876543210 — opens a chat; the user still has to press send. */
    public static String whatsAppLink(String phone, String message) {
        String n = toWhatsAppNumber(phone);
        if (n == null) return null;
        String link = "https://wa.me/" + n;
        if (message != null && !message.isEmpty()) {
            try {
                link += "?text=" + java.net.URLEncoder.encode(message, "UTF-8").replace("+", "%20");
            } catch (java.io.UnsupportedEncodingException e) {
                throw new IllegalStateException(e);
            }
        }
        return link;
    }

    /** Initials for the round avatar: "Milan Tower" -> "MT", "rahul" -> "R". */
    public static String initials(String name) {
        if (name == null) return "?";
        String[] parts = name.trim().split("\\s+");
        StringBuilder sb = new StringBuilder();
        for (String part : parts) {
            if (!part.isEmpty() && Character.isLetterOrDigit(part.charAt(0))) {
                sb.append(Character.toUpperCase(part.charAt(0)));
                if (sb.length() == 2) break;
            }
        }
        return sb.length() == 0 ? "?" : sb.toString();
    }
}
