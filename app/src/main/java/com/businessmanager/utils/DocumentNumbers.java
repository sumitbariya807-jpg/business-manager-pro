package com.businessmanager.utils;

/**
 * Builds document numbers such as QT-2026-001, INV-2026-014, RCPT-2026-120.
 * The sequence counter lives in app_settings and only ever increases, and each number
 * column has a UNIQUE index, so two documents can never share a number.
 */
public final class DocumentNumbers {

    private DocumentNumbers() {
    }

    public static String format(String prefix, int year, long sequence) {
        if (sequence < 1) {
            throw new IllegalArgumentException("Sequence starts at 1");
        }
        String seq = Long.toString(sequence);
        StringBuilder sb = new StringBuilder();
        String p = prefix == null ? "" : prefix.trim();
        if (!p.isEmpty()) {
            sb.append(p).append('-');
        }
        sb.append(year).append('-');
        for (int i = seq.length(); i < 3; i++) {
            sb.append('0');
        }
        return sb.append(seq).toString();
    }
}
