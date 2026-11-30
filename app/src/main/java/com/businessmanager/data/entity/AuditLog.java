package com.businessmanager.data.entity;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/**
 * Audit trail: one row per important financial change (created, edited, deleted, paid...).
 * Rows are only ever inserted, never edited.
 */
@Entity(tableName = "audit_log",
        indices = {@Index(value = {"entity_type", "entity_id"}), @Index("created_at")})
public class AuditLog {

    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    public long id;

    /** "invoice", "payment", "quotation", "expense", "purchase", "customer" ... */
    @NonNull
    @ColumnInfo(name = "entity_type")
    public String entityType = "";

    @ColumnInfo(name = "entity_id")
    public long entityId;

    @NonNull
    @ColumnInfo(name = "action")
    public AuditAction action = AuditAction.UPDATE;

    /** Human-readable description, e.g. "Payment Rs. 20,000.00 recorded on INV-2026-001". */
    @NonNull
    @ColumnInfo(name = "summary")
    public String summary = "";

    @ColumnInfo(name = "created_at")
    public long createdAt;

    public AuditLog() {
    }
}
