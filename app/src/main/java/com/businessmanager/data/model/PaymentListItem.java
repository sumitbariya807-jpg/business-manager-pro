package com.businessmanager.data.model;

import androidx.annotation.Nullable;

import com.businessmanager.data.entity.PaymentMode;

public class PaymentListItem {
    public long id;
    public String receiptNumber;
    public long customerId;
    public String customerName;
    @Nullable
    public Long invoiceId;
    @Nullable
    public String invoiceNumber;
    public long paymentDate;
    public long amountPaise;
    public PaymentMode mode;
    @Nullable
    public String transactionReference;
}
