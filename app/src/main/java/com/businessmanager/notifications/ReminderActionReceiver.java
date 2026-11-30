package com.businessmanager.notifications;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.widget.Toast;

import com.businessmanager.R;
import com.businessmanager.data.repository.ReminderRepository;
import com.businessmanager.utils.AppExecutors;

import android.app.Application;

/** Handles the "Mark resolved" button on a reminder notification. */
public class ReminderActionReceiver extends BroadcastReceiver {

    public static final String ACTION_RESOLVE = "com.businessmanager.action.RESOLVE_REMINDER";
    public static final String EXTRA_INVOICE_ID = "invoice_id";

    @Override
    public void onReceive(Context context, Intent intent) {
        if (!ACTION_RESOLVE.equals(intent.getAction())) return;
        long invoiceId = intent.getLongExtra(EXTRA_INVOICE_ID, 0);
        if (invoiceId <= 0) return;
        Application app = (Application) context.getApplicationContext();
        PendingResult pending = goAsync();
        AppExecutors.diskIO().execute(() -> {
            try {
                new ReminderRepository(app).resolveSync(invoiceId);
                NotificationHelper.cancelForInvoice(app, invoiceId);
            } finally {
                pending.finish();
            }
        });
        Toast.makeText(context, R.string.reminders_resolved, Toast.LENGTH_SHORT).show();
    }
}
