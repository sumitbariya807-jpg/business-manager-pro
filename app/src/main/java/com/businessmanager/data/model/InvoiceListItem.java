package com.businessmanager.data.model;

import com.businessmanager.data.entity.InvoiceStatus;

/** Invoice row for lists and the pending payment tracker. */
public class InvoiceListItem {
    public long id;
    public String invoiceNumber;
    public long customerId;
    public String customerName;
    public long invoiceDate;
    public long dueDate;
    /** Stored status; use InvoiceStatusCalculator.effectiveStatus() to show OVERDUE. */
    public InvoiceStatus status;
    public long totalPaise;
    public long amountPaidPaise;

    public long balancePaise() {
        return totalPaise - amountPaidPaise;
    }
}
