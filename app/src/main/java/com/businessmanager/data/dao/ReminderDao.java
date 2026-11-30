package com.businessmanager.data.dao;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import com.businessmanager.data.entity.Reminder;

import java.util.List;

@Dao
public interface ReminderDao {

    /**
     * Returns -1 when the same (invoice, type, day) reminder already exists,
     * which is how duplicate notifications are prevented.
     */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    long insertIfNew(Reminder reminder);

    @Query("UPDATE reminders SET notified_at = :now WHERE id = :id")
    int markNotified(long id, long now);

    /** Resolves every reminder of an invoice; the worker skips resolved invoices. */
    @Query("UPDATE reminders SET is_resolved = 1 WHERE invoice_id = :invoiceId")
    int resolveForInvoice(long invoiceId);

    /** Re-enables reminders, e.g. when a deleted payment makes a PAID invoice unpaid again. */
    @Query("UPDATE reminders SET is_resolved = 0 WHERE invoice_id = :invoiceId")
    int unresolveForInvoice(long invoiceId);

    @Query("SELECT COUNT(*) FROM reminders WHERE invoice_id = :invoiceId AND is_resolved = 1")
    int resolvedCount(long invoiceId);

    @Query("SELECT * FROM reminders WHERE invoice_id = :invoiceId ORDER BY scheduled_date DESC")
    List<Reminder> getForInvoice(long invoiceId);

    /** Invoices whose reminders the user switched off ("Mark resolved"). */
    @Query("SELECT DISTINCT invoice_id FROM reminders WHERE is_resolved = 1")
    List<Long> resolvedInvoiceIds();
}
