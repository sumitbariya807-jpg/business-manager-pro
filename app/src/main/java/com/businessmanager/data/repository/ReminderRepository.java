package com.businessmanager.data.repository;

import android.app.Application;

import androidx.annotation.WorkerThread;

import com.businessmanager.data.database.AppDatabase;
import com.businessmanager.data.entity.AuditAction;
import com.businessmanager.data.entity.Invoice;
import com.businessmanager.data.entity.Reminder;
import com.businessmanager.data.entity.ReminderType;

/** Used by the reminder worker (Phase 7) and the "Mark resolved" action. */
public class ReminderRepository extends BaseRepository {

    public ReminderRepository(Application app) {
        this(AppDatabase.getInstance(app));
    }

    public ReminderRepository(AppDatabase db) {
        super(db);
    }

    /**
     * Registers a reminder for (invoice, type, day). Returns the new id, or -1 if this exact
     * reminder already exists — in which case NO notification should be shown again.
     */
    @WorkerThread
    public long createIfNewSync(long invoiceId, ReminderType type, long dayEpoch) {
        Reminder r = new Reminder();
        r.invoiceId = invoiceId;
        r.reminderType = type;
        r.scheduledDate = dayEpoch;
        r.createdAt = now();
        return db.reminderDao().insertIfNew(r);
    }

    @WorkerThread
    public void markNotifiedSync(long reminderId) {
        db.reminderDao().markNotified(reminderId, now());
    }

    @WorkerThread
    public boolean isResolvedSync(long invoiceId) {
        return db.reminderDao().resolvedCount(invoiceId) > 0;
    }

    /** "Mark as resolved": stop reminding about this invoice. */
    @WorkerThread
    public RepoResult<Boolean> resolveSync(long invoiceId) {
        return tx(() -> {
            Invoice inv = db.invoiceDao().getById(invoiceId);
            if (inv == null) throw BusinessException.notFound("Invoice no longer exists");
            // Make sure at least one row exists to carry the resolved flag.
            createIfNewSync(invoiceId, ReminderType.DUE_TODAY, todayEpochDay());
            db.reminderDao().resolveForInvoice(invoiceId);
            audit("invoice", invoiceId, AuditAction.STATUS_CHANGE, "Reminders resolved for " + inv.invoiceNumber);
            return true;
        }, null);
    }
}
