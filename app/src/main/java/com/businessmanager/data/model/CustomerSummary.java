package com.businessmanager.data.model;

import androidx.annotation.Nullable;

/** Customer row with totals calculated live from invoices and payments. */
public class CustomerSummary {
    public long id;
    public String name;
    public String phone;
    @Nullable
    public String companyName;
    public boolean isArchived;
    /** Sum of non-draft, non-cancelled invoices. */
    public long totalInvoicedPaise;
    /** Sum of all payments received from this customer. */
    public long totalReceivedPaise;
    /** Unpaid balance of open invoices. */
    public long outstandingPaise;
    /** Latest quotation / invoice / payment date (epoch day), null if none. */
    @Nullable
    public Long lastTransactionDate;
}
