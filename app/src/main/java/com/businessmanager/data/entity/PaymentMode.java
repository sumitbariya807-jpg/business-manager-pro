package com.businessmanager.data.entity;

/** How money was paid or received. Stored in the database as its name (TEXT). Never rename a constant once released. */
public enum PaymentMode {
    CASH,
    UPI,
    BANK_TRANSFER,
    CHEQUE,
    OTHER;
}
