package com.businessmanager.data.entity;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/**
 * A customer. Totals (invoiced, received, outstanding) are NOT stored here — they are
 * always calculated from invoices and payments (see CustomerSummary), so they can never drift.
 */
@Entity(tableName = "customers",
        indices = {@Index("name"), @Index("phone")})
public class Customer {

    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    public long id;

    @NonNull
    @ColumnInfo(name = "name")
    public String name = "";

    @NonNull
    @ColumnInfo(name = "phone")
    public String phone = "";

    @Nullable
    @ColumnInfo(name = "email")
    public String email;

    @Nullable
    @ColumnInfo(name = "address")
    public String address;

    /** Company or building name, e.g. "Milan Tower". */
    @Nullable
    @ColumnInfo(name = "company_name")
    public String companyName;

    @Nullable
    @ColumnInfo(name = "notes")
    public String notes;

    /** Hidden from pickers but kept, because invoices still reference it. */
    @ColumnInfo(name = "is_archived")
    public boolean isArchived;

    @ColumnInfo(name = "created_at")
    public long createdAt;

    @ColumnInfo(name = "updated_at")
    public long updatedAt;

    public Customer() {
    }
}
