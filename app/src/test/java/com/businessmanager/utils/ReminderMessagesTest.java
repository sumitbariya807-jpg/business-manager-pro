package com.businessmanager.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.time.LocalDate;

import org.junit.Test;

public class ReminderMessagesTest {

    private static final long DUE = LocalDate.of(2026, 11, 15).toEpochDay();

    @Test
    public void notificationMatchesBriefExample() {
        assertEquals("Payment Reminder: Milan Tower has Rs. 20,000.00 pending. Invoice INV-2026-001 was due on "
                        + "15 November 2026 (2 days overdue).",
                ReminderMessages.notification("Milan Tower", 2_000_000, "INV-2026-001", DUE, DUE + 2));
        assertTrue(ReminderMessages.notification("A", 100, "INV-1", DUE, DUE).endsWith("is due today."));
        assertTrue(ReminderMessages.notification("A", 100, "INV-1", DUE, DUE - 1).endsWith("(in 1 day)."));
    }

    @Test
    public void whatsAppMessage() {
        String m = ReminderMessages.whatsApp("Milan Tower", "INV-2026-001", DUE - 10, 5_000_000, 2_000_000,
                DUE, DUE + 1, "Shree Mandap", "UPI: shree@okaxis");
        assertTrue(m.startsWith("Dear Milan Tower,"));
        assertTrue(m.contains("Rs. 20,000.00 is pending against invoice INV-2026-001"));
        assertTrue(m.contains("was due on 15 November 2026"));
        assertTrue(m.contains("UPI: shree@okaxis"));
        assertTrue(m.endsWith("Shree Mandap"));
    }

    @Test
    public void weeklySummary() {
        assertEquals("1 invoice is overdue (Rs. 500.00). Total pending from 3 invoices: Rs. 1,000.00.",
                ReminderMessages.weeklySummary(1, 50_000, 3, 100_000));
    }
}
