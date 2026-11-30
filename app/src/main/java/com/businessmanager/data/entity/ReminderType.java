package com.businessmanager.data.entity;

/** Payment reminder kinds. Stored in the database as its name (TEXT). Never rename a constant once released. */
public enum ReminderType {
    BEFORE_DUE,
    DUE_TODAY,
    OVERDUE_DAILY,
    WEEKLY_SUMMARY,
    LONG_PENDING;
}
