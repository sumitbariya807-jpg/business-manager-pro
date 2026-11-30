package com.businessmanager.utils;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class CsvWriterTest {

    @Test
    public void escapesCommasQuotesAndNewlines() {
        assertEquals("plain", CsvWriter.escape("plain"));
        assertEquals("\"Milan Tower, Andheri\"", CsvWriter.escape("Milan Tower, Andheri"));
        assertEquals("\"5\"\" LED\"", CsvWriter.escape("5\" LED"));
        assertEquals("\"line1\nline2\"", CsvWriter.escape("line1\nline2"));
    }

    @Test
    public void blocksSpreadsheetFormulas() {
        assertEquals("'=SUM(A1)", CsvWriter.escape("=SUM(A1)"));
        assertEquals("'@cmd", CsvWriter.escape("@cmd"));
        assertEquals("-1500.00", CsvWriter.escape("-1500.00")); // a real negative number stays a number
    }

    @Test
    public void moneyAsPlainRupees() {
        assertEquals("36150.00", CsvWriter.money(3_615_000));
        assertEquals("0.05", CsvWriter.money(5));
        assertEquals("-12.50", CsvWriter.money(-1250));
    }

    @Test
    public void rowsUseCrLfAndBom() {
        String csv = new CsvWriter().row("a", 1, null).toString();
        assertEquals("﻿a,1,\r\n", csv);
    }
}
