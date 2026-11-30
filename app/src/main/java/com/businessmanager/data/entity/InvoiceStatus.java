package com.businessmanager.data.entity;

/**
 * Invoice status. DRAFT, UNPAID, PARTIALLY_PAID, PAID and CANCELLED are stored.
 * OVERDUE is never stored: it is calculated from the due date every time it is shown
 * (see InvoiceStatusCalculator), so it can never be out of date.
 */
public enum InvoiceStatus {
    DRAFT,
    UNPAID,
    PARTIALLY_PAID,
    PAID,
    OVERDUE,
    CANCELLED
}
