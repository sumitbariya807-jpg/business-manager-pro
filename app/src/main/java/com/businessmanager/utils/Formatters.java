package com.businessmanager.utils;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Display formatting for dates and enum names. */
public final class Formatters {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH);

    private Formatters() {
    }

    /** Epoch day -> "16 Nov 2026" */
    public static String date(long epochDay) {
        return LocalDate.ofEpochDay(epochDay).format(DATE);
    }

    /** "PARTIALLY_PAID" -> "Partially paid", "UPI" -> "UPI" */
    public static String enumLabel(String enumName) {
        if (enumName == null || enumName.isEmpty()) return "";
        if (enumName.equals("UPI") || enumName.equals("GST")) return enumName;
        String s = enumName.replace('_', ' ').toLowerCase(Locale.ENGLISH);
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    /** Timestamp in millis -> "17 Nov 2026, 9:05 PM" in the phone's time zone. */
    public static String dateTime(long millis) {
        return java.time.Instant.ofEpochMilli(millis).atZone(java.time.ZoneId.systemDefault())
                .format(java.time.format.DateTimeFormatter.ofPattern("dd MMM yyyy, h:mm a", Locale.ENGLISH));
    }
}
