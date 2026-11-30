package com.businessmanager.data.entity;

/** Quotation lifecycle. Stored in the database as its name (TEXT). Never rename a constant once released. */
public enum QuotationStatus {
    PENDING,
    ACCEPTED,
    REJECTED;
}
