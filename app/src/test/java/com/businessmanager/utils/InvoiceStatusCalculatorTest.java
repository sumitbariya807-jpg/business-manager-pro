package com.businessmanager.utils;

import static com.businessmanager.data.entity.InvoiceStatus.CANCELLED;
import static com.businessmanager.data.entity.InvoiceStatus.DRAFT;
import static com.businessmanager.data.entity.InvoiceStatus.OVERDUE;
import static com.businessmanager.data.entity.InvoiceStatus.PAID;
import static com.businessmanager.data.entity.InvoiceStatus.PARTIALLY_PAID;
import static com.businessmanager.data.entity.InvoiceStatus.UNPAID;
import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class InvoiceStatusCalculatorTest {

    private static final long TOTAL = 5_000_000; // Rs. 50,000 example from the brief

    @Test
    public void partialPaymentsFromBrief() {
        assertEquals(UNPAID, InvoiceStatusCalculator.storedStatus(UNPAID, TOTAL, 0));
        assertEquals(PARTIALLY_PAID, InvoiceStatusCalculator.storedStatus(UNPAID, TOTAL, 2_000_000));
        assertEquals(PARTIALLY_PAID, InvoiceStatusCalculator.storedStatus(PARTIALLY_PAID, TOTAL, 3_000_000));
        assertEquals(PAID, InvoiceStatusCalculator.storedStatus(PARTIALLY_PAID, TOTAL, 5_000_000));
        // Payment deleted -> goes back
        assertEquals(UNPAID, InvoiceStatusCalculator.storedStatus(PAID, TOTAL, 0));
    }

    @Test
    public void draftAndCancelledAreNeverChanged() {
        assertEquals(DRAFT, InvoiceStatusCalculator.storedStatus(DRAFT, TOTAL, 0));
        assertEquals(CANCELLED, InvoiceStatusCalculator.effectiveStatus(CANCELLED, TOTAL, 0, 10, 100));
    }

    @Test
    public void overdueIsCalculatedFromDueDate() {
        long due = 20_000;
        assertEquals(PARTIALLY_PAID, InvoiceStatusCalculator.effectiveStatus(UNPAID, TOTAL, 1, due, due));
        assertEquals(OVERDUE, InvoiceStatusCalculator.effectiveStatus(UNPAID, TOTAL, 1, due, due + 1));
        assertEquals(PAID, InvoiceStatusCalculator.effectiveStatus(PAID, TOTAL, TOTAL, due, due + 50));
        assertEquals(5, InvoiceStatusCalculator.overdueDays(due, due + 5));
        assertEquals(0, InvoiceStatusCalculator.overdueDays(due, due - 3));
    }

    @Test
    public void documentNumbers() {
        assertEquals("INV-2026-001", DocumentNumbers.format("INV", 2026, 1));
        assertEquals("QT-2026-042", DocumentNumbers.format("QT", 2026, 42));
        assertEquals("RCPT-2027-1234", DocumentNumbers.format("RCPT", 2027, 1234));
        assertEquals("2026-007", DocumentNumbers.format("  ", 2026, 7));
    }
}
