package com.businessmanager.notifications;

import android.Manifest;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;

import com.businessmanager.MainActivity;
import com.businessmanager.R;

/** Creates the notification channel and shows payment reminder notifications. */
public final class NotificationHelper {

    public static final String CHANNEL_REMINDERS = "payment_reminders";
    public static final String EXTRA_OPEN_INVOICE_ID = "open_invoice_id";
    public static final String EXTRA_OPEN_PENDING = "open_pending";
    private static final int SUMMARY_ID = 1;

    private NotificationHelper() {
    }

    /** Safe to call many times. */
    public static void createChannels(Context ctx) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel ch = new NotificationChannel(CHANNEL_REMINDERS,
                    ctx.getString(R.string.channel_reminders_name), NotificationManager.IMPORTANCE_DEFAULT);
            ch.setDescription(ctx.getString(R.string.channel_reminders_description));
            NotificationManager nm = ctx.getSystemService(NotificationManager.class);
            if (nm != null) nm.createNotificationChannel(ch);
        }
    }

    /** False when Android 13+ notification permission has not been granted. */
    public static boolean canNotify(Context ctx) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            return false;
        }
        return NotificationManagerCompat.from(ctx).areNotificationsEnabled();
    }

    /** One notification per invoice; tapping opens the invoice, "Mark resolved" stops reminders. */
    @SuppressWarnings("MissingPermission") // checked in canNotify()
    public static void showInvoiceReminder(Context ctx, long invoiceId, String title, String text) {
        if (!canNotify(ctx)) return;
        int notificationId = notificationId(invoiceId);
        Intent open = new Intent(ctx, MainActivity.class);
        open.putExtra(EXTRA_OPEN_INVOICE_ID, invoiceId);
        open.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent content = PendingIntent.getActivity(ctx, notificationId, open,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);

        Intent resolve = new Intent(ctx, ReminderActionReceiver.class);
        resolve.setAction(ReminderActionReceiver.ACTION_RESOLVE);
        resolve.putExtra(ReminderActionReceiver.EXTRA_INVOICE_ID, invoiceId);
        PendingIntent resolvePi = PendingIntent.getBroadcast(ctx, notificationId, resolve,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);

        NotificationCompat.Builder b = new NotificationCompat.Builder(ctx, CHANNEL_REMINDERS)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(text))
                .setContentIntent(content)
                .setAutoCancel(true)
                .setColor(ContextCompat.getColor(ctx, R.color.bm_green))
                .addAction(R.drawable.ic_received, ctx.getString(R.string.notification_mark_resolved), resolvePi)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT);
        NotificationManagerCompat.from(ctx).notify(notificationId, b.build());
    }

    /** The weekly overdue summary; tapping opens the pending payments screen. */
    @SuppressWarnings("MissingPermission")
    public static void showSummary(Context ctx, String title, String text) {
        if (!canNotify(ctx)) return;
        Intent open = new Intent(ctx, MainActivity.class);
        open.putExtra(EXTRA_OPEN_PENDING, true);
        open.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent content = PendingIntent.getActivity(ctx, SUMMARY_ID, open,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        NotificationCompat.Builder b = new NotificationCompat.Builder(ctx, CHANNEL_REMINDERS)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(text))
                .setContentIntent(content)
                .setAutoCancel(true)
                .setColor(ContextCompat.getColor(ctx, R.color.bm_green));
        NotificationManagerCompat.from(ctx).notify(SUMMARY_ID, b.build());
    }

    public static void cancelForInvoice(Context ctx, long invoiceId) {
        NotificationManagerCompat.from(ctx).cancel(notificationId(invoiceId));
    }

    /** Stable id per invoice, so a newer reminder replaces the older one for the same invoice. */
    static int notificationId(long invoiceId) {
        return 1000 + (int) (invoiceId % 1_000_000);
    }
}
