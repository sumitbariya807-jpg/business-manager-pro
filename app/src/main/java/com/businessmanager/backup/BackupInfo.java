package com.businessmanager.backup;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The backup_info.json file inside every backup zip. Tiny hand-written JSON so it can be
 * unit-tested without Android.
 */
public final class BackupInfo {

    public static final String FILE_NAME = "backup_info.json";
    public static final String FORMAT = "business-manager-pro-backup";
    public static final int FORMAT_VERSION = 1;

    public String format = FORMAT;
    public int formatVersion = FORMAT_VERSION;
    public int schemaVersion;
    public String appVersion = "";
    public long createdAtMillis;
    public String businessName = "";
    public int customers, invoices, payments, expenses, purchases, attachments;

    public String toJson() {
        return "{\n"
                + "  \"format\": " + q(format) + ",\n"
                + "  \"formatVersion\": " + formatVersion + ",\n"
                + "  \"schemaVersion\": " + schemaVersion + ",\n"
                + "  \"appVersion\": " + q(appVersion) + ",\n"
                + "  \"createdAtMillis\": " + createdAtMillis + ",\n"
                + "  \"businessName\": " + q(businessName) + ",\n"
                + "  \"customers\": " + customers + ",\n"
                + "  \"invoices\": " + invoices + ",\n"
                + "  \"payments\": " + payments + ",\n"
                + "  \"expenses\": " + expenses + ",\n"
                + "  \"purchases\": " + purchases + ",\n"
                + "  \"attachments\": " + attachments + "\n"
                + "}\n";
    }

    /** @return null when the text is not a Business Manager Pro backup description. */
    public static BackupInfo parse(String json) {
        if (json == null) return null;
        BackupInfo b = new BackupInfo();
        b.format = str(json, "format");
        if (!FORMAT.equals(b.format)) return null;
        b.formatVersion = (int) num(json, "formatVersion");
        b.schemaVersion = (int) num(json, "schemaVersion");
        b.appVersion = str(json, "appVersion");
        b.createdAtMillis = num(json, "createdAtMillis");
        b.businessName = str(json, "businessName");
        b.customers = (int) num(json, "customers");
        b.invoices = (int) num(json, "invoices");
        b.payments = (int) num(json, "payments");
        b.expenses = (int) num(json, "expenses");
        b.purchases = (int) num(json, "purchases");
        b.attachments = (int) num(json, "attachments");
        if (b.schemaVersion <= 0) return null;
        return b;
    }

    private static String q(String s) {
        StringBuilder sb = new StringBuilder("\"");
        for (char c : (s == null ? "" : s).toCharArray()) {
            if (c == '"' || c == '\\') sb.append('\\').append(c);
            else if (c == '\n') sb.append("\\n");
            else if (c < 0x20) sb.append(String.format("\\u%04x", (int) c));
            else sb.append(c);
        }
        return sb.append('"').toString();
    }

    private static String str(String json, String key) {
        Matcher m = Pattern.compile("\"" + key + "\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"").matcher(json);
        if (!m.find()) return "";
        String raw = m.group(1);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if (c == '\\' && i + 1 < raw.length()) {
                char n = raw.charAt(++i);
                if (n == 'n') sb.append('\n');
                else if (n == 'u' && i + 4 < raw.length()) {
                    sb.append((char) Integer.parseInt(raw.substring(i + 1, i + 5), 16));
                    i += 4;
                } else sb.append(n);
            } else sb.append(c);
        }
        return sb.toString();
    }

    private static long num(String json, String key) {
        Matcher m = Pattern.compile("\"" + key + "\"\\s*:\\s*(-?\\d+)").matcher(json);
        return m.find() ? Long.parseLong(m.group(1)) : 0;
    }
}
