package com.businessmanager.data.entity;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/**
 * A payment reminder for one invoice on one day. The UNIQUE index on
 * (invoice_id, reminder_type, scheduled_date) makes duplicate notifications impossible.
 */
@Entity(tableName = "reminders",
        foreignKeys = {
                @ForeignKey(entity = Invoice.class, parentColumns = "id",
                        childColumns = "invoice_id", onDelete = ForeignKey.CASCADE)
        },
        indices = {
                @Index(value = {"invoice_id", "reminder_type", "scheduled_date"}, unique = true)
        })
public class Reminder {

    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    public long id;

    @ColumnInfo(name = "invoice_id")
    public long invoiceId;

    @NonNull
    @ColumnInfo(name = "reminder_type")
    public ReminderType reminderType = ReminderType.DUE_TODAY;

    @ColumnInfo(name = "scheduled_date")
    public long scheduledDate;

    /** When the notification was shown (epoch millis), null if not yet. */
    @Nullable
    @ColumnInfo(name = "notified_at")
    public Long notifiedAt;

    /** User tapped "Mark resolved": no more reminders for this invoice. */
    @ColumnInfo(name = "is_resolved")
    public boolean isResolved;

    @ColumnInfo(name = "created_at")
    public long createdAt;

    public Reminder() {
    }
}
