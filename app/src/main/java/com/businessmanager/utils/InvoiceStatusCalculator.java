package com.businessmanager.utils;

import com.businessmanager.data.entity.InvoiceStatus;

/** Decides invoice status from the amounts and dates, so status is never set by hand. */
public final class InvoiceStatusCalculator {

    private InvoiceStatusCalculator() {
    }

    /**
     * Status to STORE after payments change. DRAFT and CANCELLED are kept as they are.
     */
    public static InvoiceStatus storedStatus(InvoiceStatus current, long totalPaise, long paidPaise) {
        if (current == InvoiceStatus.DRAFT || current == InvoiceStatus.CANCELLED) {
            return current;
        }
        if (paidPaise <= 0) {
            return InvoiceStatus.UNPAID;
        }
        if (paidPaise >= totalPaise) {
            return InvoiceStatus.PAID;
        }
        return InvoiceStatus.PARTIALLY_PAID;
    }

    /**
     * Status to SHOW today. An unpaid or partly paid invoice whose due date has passed is OVERDUE.
     *
     * @param dueEpochDay   invoice due date (epoch day)
     * @param todayEpochDay today's date (epoch day)
     */
    public static InvoiceStatus effectiveStatus(InvoiceStatus stored, long totalPaise, long paidPaise,
                                                long dueEpochDay, long todayEpochDay) {
        InvoiceStatus s = storedStatus(stored, totalPaise, paidPaise);
        if ((s == InvoiceStatus.UNPAID || s == InvoiceStatus.PARTIALLY_PAID) && dueEpochDay < todayEpochDay) {
            return InvoiceStatus.OVERDUE;
        }
        return s;
    }

    /** Days past due, 0 when not overdue. */
    public static long overdueDays(long dueEpochDay, long todayEpochDay) {
        return Math.max(0, todayEpochDay - dueEpochDay);
    }
}
