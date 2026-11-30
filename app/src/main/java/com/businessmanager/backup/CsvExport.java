package com.businessmanager.backup;

import com.businessmanager.utils.CsvWriter;
import com.businessmanager.utils.QuantityUtils;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Makes raw database values readable in a spreadsheet, using the column naming rules:
 * *_paise = money (Rs.), *_milli = quantity, *_bp = percent, *_date / valid_until = day,
 * *_at = timestamp. Pure Java (unit-tested).
 */
public final class CsvExport {

    /** Business tables exported as CSV (not settings, reminders or the audit log internals). */
    public static final String[] TABLES = {"customers", "quotations", "quotation_items", "invoices", "invoice_items",
            "payments", "expenses", "suppliers", "purchases", "inventory_items", "inventory_transactions", "audit_log"};

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.ENGLISH);
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.ENGLISH);

    private CsvExport() {
    }

    /** Column header shown in the CSV: amount_paise -> amount_rs. */
    public static String header(String column) {
        if (column.endsWith("_paise")) return column.substring(0, column.length() - 6) + "_rs";
        if (column.endsWith("_milli")) return column.substring(0, column.length() - 6);
        if (column.endsWith("_bp")) return column.substring(0, column.length() - 3) + "_percent";
        return column;
    }

    public static String cell(String column, String raw, ZoneId zone) {
        if (raw == null) return "";
        try {
            if (column.endsWith("_paise")) return CsvWriter.money(Long.parseLong(raw));
            if (column.endsWith("_milli")) return QuantityUtils.formatMilli(Long.parseLong(raw));
            if (column.endsWith("_bp")) return QuantityUtils.formatPercentBp(Integer.parseInt(raw));
            if (isDayColumn(column)) return LocalDate.ofEpochDay(Long.parseLong(raw)).format(DAY);
            if (column.endsWith("_at")) {
                long ms = Long.parseLong(raw);
                return ms <= 0 ? "" : Instant.ofEpochMilli(ms).atZone(zone).format(TIME);
            }
        } catch (RuntimeException e) {
            return raw; // unexpected value: keep as stored
        }
        return raw;
    }

    static boolean isDayColumn(String c) {
        return (c.endsWith("_date") && !c.startsWith("remind_")) || c.equals("valid_until");
    }

    public static String readme() {
        return "Business Manager Pro - data export\r\n\r\n"
                + "One CSV file per table. Open them in Excel or Google Sheets.\r\n"
                + "Columns ending in _rs are amounts in rupees. Dates are yyyy-MM-dd.\r\n"
                + "Ids link the files together, e.g. invoices.customer_id = customers.id.\r\n"
                + "This export is for reading only. To move your data to another phone, use 'Back up now' "
                + "(a .zip that can be restored).\r\n";
    }
}
