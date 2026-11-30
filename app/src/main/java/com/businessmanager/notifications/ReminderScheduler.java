package com.businessmanager.notifications;

import android.content.Context;

import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.ExistingWorkPolicy;
import androidx.work.OneTimeWorkRequest;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.concurrent.TimeUnit;

/** Schedules the daily reminder check (about 9:00 AM) with WorkManager. */
public final class ReminderScheduler {

    private static final String DAILY = "payment_reminders_daily";
    private static final String NOW = "payment_reminders_now";
    private static final LocalTime RUN_AT = LocalTime.of(9, 0);

    private ReminderScheduler() {
    }

    /** Safe to call on every app start: an existing schedule is kept. */
    public static void schedule(Context ctx) {
        long delay = Duration.between(LocalDateTime.now(), nextRun(LocalDateTime.now())).toMillis();
        PeriodicWorkRequest req = new PeriodicWorkRequest.Builder(ReminderWorker.class, 1, TimeUnit.DAYS)
                .setInitialDelay(delay, TimeUnit.MILLISECONDS)
                .build();
        WorkManager.getInstance(ctx).enqueueUniquePeriodicWork(DAILY, ExistingPeriodicWorkPolicy.KEEP, req);
    }

    /** "Check now" button in Settings. */
    public static void runNow(Context ctx) {
        WorkManager.getInstance(ctx).enqueueUniqueWork(NOW, ExistingWorkPolicy.REPLACE,
                OneTimeWorkRequest.from(ReminderWorker.class));
    }

    static LocalDateTime nextRun(LocalDateTime now) {
        LocalDateTime today = now.toLocalDate().atTime(RUN_AT);
        return now.isBefore(today) ? today : today.plusDays(1);
    }
}
