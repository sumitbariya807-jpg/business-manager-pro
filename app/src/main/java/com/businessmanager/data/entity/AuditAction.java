package com.businessmanager.data.entity;

/** Actions recorded in the audit trail. Stored in the database as its name (TEXT). Never rename a constant once released. */
public enum AuditAction {
    CREATE,
    UPDATE,
    DELETE,
    STATUS_CHANGE,
    PAYMENT_RECORDED,
    CONVERTED,
    BACKUP,
    RESTORE;
}
