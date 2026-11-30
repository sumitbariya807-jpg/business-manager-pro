package com.businessmanager.data.entity;

/** How transport is charged on a quotation or invoice. Stored in the database as its name (TEXT). Never rename a constant once released. */
public enum TransportType {
    NONE,
    ONE_WAY,
    BOTH_WAYS,
    CUSTOM;
}
