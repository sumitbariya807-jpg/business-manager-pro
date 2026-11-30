package com.businessmanager.utils;

/**
 * Quantities are stored in thousandths (milli) as a long: 2.5 kg = 2500, 500 sq. ft. = 500000.
 * Up to 3 decimal places are allowed.
 */
public final class QuantityUtils {

    private QuantityUtils() {
    }

    /** "2.5" -> 2500, "500" -> 500000, "1,000" -> 1000000. */
    public static long parseMilli(String input) {
        if (input == null) throw new NumberFormatException("Quantity is empty");
        String s = input.trim().replace(",", "");
        if (s.isEmpty()) throw new NumberFormatException("Quantity is empty");
        if (!s.matches("\\d*(\\.\\d*)?") || s.equals(".")) {
            throw new NumberFormatException("Invalid quantity: " + input);
        }
        int dot = s.indexOf('.');
        String whole = dot < 0 ? s : s.substring(0, dot);
        String frac = dot < 0 ? "" : s.substring(dot + 1);
        if (frac.length() > 3) throw new NumberFormatException("Use at most 3 decimal places");
        if (whole.isEmpty()) whole = "0";
        while (frac.length() < 3) frac += "0";
        return Math.addExact(Math.multiplyExact(Long.parseLong(whole), 1000L), Long.parseLong(frac));
    }

    /** 2500 -> "2.5", 500000 -> "500", 1250 -> "1.25" (no grouping, for editing). */
    public static String formatMilli(long milli) {
        long whole = milli / 1000;
        long frac = Math.abs(milli % 1000);
        if (frac == 0) return Long.toString(whole);
        String f = String.format(java.util.Locale.ENGLISH, "%03d", frac);
        while (f.endsWith("0")) f = f.substring(0, f.length() - 1);
        return (milli < 0 && whole == 0 ? "-" : "") + whole + "." + f;
    }

    /** For display with Indian grouping: 2000000 -> "2,000". */
    public static String formatMilliGrouped(long milli) {
        String plain = formatMilli(milli);
        int dot = plain.indexOf('.');
        String whole = dot < 0 ? plain : plain.substring(0, dot);
        String rest = dot < 0 ? "" : plain.substring(dot);
        boolean neg = whole.startsWith("-");
        if (neg) whole = whole.substring(1);
        return (neg ? "-" : "") + MoneyUtils.groupIndian(whole) + rest;
    }

    /** Tax rate: "18" -> 1800 bp, "2.5" -> 250 bp. Max 2 decimals, 0-100%. */
    public static int parsePercentBp(String input) {
        if (input == null || input.trim().isEmpty()) return 0;
        String s = input.trim().replace("%", "");
        if (!s.matches("\\d*(\\.\\d{0,2})?") || s.equals(".")) {
            throw new NumberFormatException("Invalid percentage: " + input);
        }
        int dot = s.indexOf('.');
        String whole = dot < 0 ? s : s.substring(0, dot);
        String frac = dot < 0 ? "" : s.substring(dot + 1);
        if (whole.isEmpty()) whole = "0";
        while (frac.length() < 2) frac += "0";
        long bp = Long.parseLong(whole) * 100 + Long.parseLong(frac);
        if (bp > 10_000) throw new NumberFormatException("Percentage cannot exceed 100");
        return (int) bp;
    }

    /** 1800 -> "18", 250 -> "2.5", 1825 -> "18.25" */
    public static String formatPercentBp(int bp) {
        int whole = bp / 100, frac = bp % 100;
        if (frac == 0) return Integer.toString(whole);
        return frac % 10 == 0 ? whole + "." + (frac / 10) : whole + "." + String.format(java.util.Locale.ENGLISH, "%02d", frac);
    }
}
