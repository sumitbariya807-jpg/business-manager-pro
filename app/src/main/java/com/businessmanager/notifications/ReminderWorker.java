package com.businessmanager.notifications;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.businessmanager.R;
import com.businessmanager.data.database.AppDatabase;
import com.businessmanager.data.entity.AppSettings;
import com.businessmanager.data.model.InvoiceListItem;
import com.businessmanager.data.repository.ReminderRepository;
import com.businessmanager.utils.ReminderMessages;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Runs once a day (and on demand from Settings). Shows reminders for invoices that are due soon,
 * due today or overdue, plus a weekly summary. WorkManager keeps the schedule across app restarts
 * and phone reboots.
 */
public class ReminderWorker extends Worker {

    static final String PREFS = "reminder_worker";
    static final String KEY_LAST_SUMMARY = "last_weekly_summary_day";
    /** At most this many individual notifications per run; the rest are covered by the summary. */
    static final int MAX_NOTIFICATIONS = 15;

    public ReminderWorker(@NonNull Context context, @NonNull WorkerParameters params) {
        super(context, params);
    }

    @NonNull
    @Override
    public Result doWork() {
        Context ctx = getApplicationContext();
        try {
            run(ctx, LocalDate.now().toEpochDay());
            return Result.success();
        } catch (RuntimeException e) {
            return Result.retry();
        }
    }

    /** The actual work; public so it can be called from tests and "Check now". Returns notifications shown. */
    public static int run(Context ctx, long today) {
        AppDatabase db = AppDatabase.getInstance(ctx);
        AppSettings s = db.appSettingsDao().getNow();
        if (s == null) s = new AppSettings();
        ReminderPlanner.Prefs prefs = new ReminderPlanner.Prefs(s.remindDaysBefore, s.remindOnDueDate,
                s.dailyOverdueReminders, s.longPendingDays);

        List<InvoiceListItem> open = db.invoiceDao().getOpenNow();
        List<ReminderPlanner.InvoiceInfo> infos = new ArrayList<>();
        long overdueTotal = 0, pendingTotal = 0;
        int overdueCount = 0;
        for (InvoiceListItem i : open) {
            infos.add(new ReminderPlanner.InvoiceInfo(i.id, i.invoiceNumber, i.customerName, i.dueDate, i.balancePaise()));
            pendingTotal += i.balancePaise();
            if (i.dueDate < today) {
                overdueCount++;
                overdueTotal += i.balancePaise();
            }
        }
        Set<Long> resolved = new HashSet<>(db.reminderDao().resolvedInvoiceIds());
        ReminderRepository reminders = new ReminderRepository(db);
        int shown = 0;
        for (ReminderPlanner.Planned p : ReminderPlanner.plan(infos, resolved, prefs, today)) {
            long rowId = reminders.createIfNewSync(p.invoice.id, p.type, p.scheduledDay);
            if (rowId <= 0) continue; // already notified for this invoice/type/day
            if (shown < MAX_NOTIFICATIONS) {
                NotificationHelper.showInvoiceReminder(ctx, p.invoice.id,
                        ctx.getString(R.string.notification_title, p.invoice.customer), p.text);
                reminders.markNotifiedSync(rowId);
                shown++;
            }
        }

        SharedPreferences sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        long last = sp.getLong(KEY_LAST_SUMMARY, 0);
        if (s.weeklyOverdueSummary && overdueCount > 0 && ReminderPlanner.weeklySummaryDue(today, last)) {
            NotificationHelper.showSummary(ctx, ctx.getString(R.string.notification_summary_title),
                    ReminderMessages.weeklySummary(overdueCount, overdueTotal, open.size(), pendingTotal));
            sp.edit().putLong(KEY_LAST_SUMMARY, today).apply();
        }
        return shown;
    }
}
