package com.businessmanager.utils;

import java.util.List;

/**
 * Builds RFC 4180 CSV text that opens correctly in Excel and Google Sheets.
 * Cells with commas, quotes or line breaks are quoted; cells that start with = + - @ are
 * prefixed with an apostrophe so a spreadsheet never runs them as formulas.
 */
public final class CsvWriter {

    private final StringBuilder sb = new StringBuilder();

    /** Starts with a UTF-8 byte-order mark so Excel shows "₹" and Indian names correctly. */
    public CsvWriter() {
        sb.append('﻿');
    }

    public CsvWriter row(Object... cells) {
        for (int i = 0; i < cells.length; i++) {
            if (i > 0) sb.append(',');
            sb.append(escape(cells[i] == null ? "" : String.valueOf(cells[i])));
        }
        sb.append("\r\n");
        return this;
    }

    public CsvWriter row(List<String> cells) {
        return row(cells.toArray());
    }

    public CsvWriter blank() {
        sb.append("\r\n");
        return this;
    }

    public static String escape(String s) {
        if (!s.isEmpty() && "=+-@".indexOf(s.charAt(0)) >= 0 && !isNumber(s)) s = "'" + s;
        boolean quote = s.indexOf(',') >= 0 || s.indexOf('"') >= 0 || s.indexOf('\n') >= 0 || s.indexOf('\r') >= 0;
        return quote ? '"' + s.replace("\"", "\"\"") + '"' : s;
    }

    /** "-1500.00" is a real number, not a formula. */
    private static boolean isNumber(String s) {
        return s.matches("-?\\d+(\\.\\d+)?");
    }

    /** Paise as a plain number for spreadsheets: 3615000 -> "36150.00". */
    public static String money(long paise) {
        long abs = Math.abs(paise);
        return (paise < 0 ? "-" : "") + (abs / 100) + "." + (abs % 100 < 10 ? "0" : "") + (abs % 100);
    }

    @Override
    public String toString() {
        return sb.toString();
    }
}
