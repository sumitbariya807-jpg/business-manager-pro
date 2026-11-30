package com.businessmanager.data.model;

import androidx.annotation.Nullable;

import com.businessmanager.data.entity.QuotationStatus;

public class QuotationListItem {
    public long id;
    public String quotationNumber;
    public long customerId;
    public String customerName;
    public long quotationDate;
    @Nullable
    public String projectName;
    public QuotationStatus status;
    public long grandTotalPaise;
    /** Set when this quotation has been converted. */
    @Nullable
    public Long invoiceId;
    @Nullable
    public String invoiceNumber;
}
