package com.businessmanager.notifications;

import com.businessmanager.data.entity.ReminderType;
import com.businessmanager.utils.ReminderMessages;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Decides which payment reminders are due today. Pure Java (no Android), fully unit-tested.
 *
 * Each planned reminder carries a (type, scheduledDay) key. The reminders table has a UNIQUE
 * index on (invoice, type, day), so running the worker twice on the same day can never show
 * the same notification twice.
 *
 * Rules:
 *  - BEFORE_DUE   once, starting {@code daysBefore} days before the due date.
 *  - DUE_TODAY    on the due date.
 *  - OVERDUE_DAILY every day while overdue (if daily reminders are on), otherwise once on the
 *                 first overdue day.
 *  - LONG_PENDING once a week (Mondays' key) when overdue by {@code longPendingDays} or more;
 *                 replaces the daily reminder for very old invoices.
 *  Paid, cancelled, draft and "resolved" invoices never get reminders.
 */
public final class ReminderPlanner {

    private ReminderPlanner() {
    }

    /** An open invoice (only UNPAID / PARTIALLY_PAID with a balance should be passed in). */
    public static final class InvoiceInfo {
        public final long id;
        public final String number;
        public final String customer;
        public final long dueDay;
        public final long balancePaise;

        public InvoiceInfo(long id, String number, String customer, long dueDay, long balancePaise) {
            this.id = id;
            this.number = number;
            this.customer = customer;
            this.dueDay = dueDay;
            this.balancePaise = balancePaise;
        }
    }

    public static final class Prefs {
        public final int daysBefore;
        public final boolean onDueDate;
        public final boolean dailyOverdue;
        public final int longPendingDays;

        public Prefs(int daysBefore, boolean onDueDate, boolean dailyOverdue, int longPendingDays) {
            this.daysBefore = daysBefore;
            this.onDueDate = onDueDate;
            this.dailyOverdue = dailyOverdue;
            this.longPendingDays = longPendingDays;
        }
    }

    public static final class Planned {
        public final InvoiceInfo invoice;
        public final ReminderType type;
        public final long scheduledDay;
        public final String text;

        Planned(InvoiceInfo invoice, ReminderType type, long scheduledDay, String text) {
            this.invoice = invoice;
            this.type = type;
            this.scheduledDay = scheduledDay;
            this.text = text;
        }
    }

    public static List<Planned> plan(List<InvoiceInfo> open, Set<Long> resolved, Prefs prefs, long today) {
        List<Planned> out = new ArrayList<>();
        for (InvoiceInfo inv : open) {
            if (inv.balancePaise <= 0 || resolved.contains(inv.id)) continue;
            String text = ReminderMessages.notification(inv.customer, inv.balancePaise, inv.number, inv.dueDay, today);
            long due = inv.dueDay;
            if (today < due) {
                if (prefs.daysBefore > 0 && today >= due - prefs.daysBefore) {
                    out.add(new Planned(inv, ReminderType.BEFORE_DUE, due - prefs.daysBefore, text));
                }
            } else if (today == due) {
                if (prefs.onDueDate) out.add(new Planned(inv, ReminderType.DUE_TODAY, today, text));
            } else {
                long overdueDays = today - due;
                if (prefs.longPendingDays > 0 && overdueDays >= prefs.longPendingDays) {
                    out.add(new Planned(inv, ReminderType.LONG_PENDING, weekKey(today), text));
                } else if (prefs.dailyOverdue) {
                    out.add(new Planned(inv, ReminderType.OVERDUE_DAILY, today, text));
                } else {
                    out.add(new Planned(inv, ReminderType.OVERDUE_DAILY, due + 1, text));
                }
            }
        }
        return out;
    }

    /** The Monday of the week containing {@code day} (so weekly reminders share one key per week). */
    static long weekKey(long day) {
        LocalDate d = LocalDate.ofEpochDay(day);
        return d.minusDays(d.getDayOfWeek().getValue() - DayOfWeek.MONDAY.getValue()).toEpochDay();
    }

    /** Weekly overdue summary: on Mondays, or if a week has passed since the last one. */
    public static boolean weeklySummaryDue(long today, long lastSentDay) {
        if (lastSentDay == today) return false;
        boolean monday = LocalDate.ofEpochDay(today).getDayOfWeek() == DayOfWeek.MONDAY;
        return monday || today - lastSentDay >= 7;
    }
}
