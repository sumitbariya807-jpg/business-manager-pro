package com.businessmanager;

import android.app.Application;

import com.businessmanager.notifications.NotificationHelper;
import com.businessmanager.notifications.ReminderScheduler;
import com.businessmanager.security.AppLock;
import com.businessmanager.utils.ThemeHelper;

/**
 * Runs once when the app process starts, before any screen is shown.
 * Registered in AndroidManifest.xml via android:name=".BusinessManagerApp".
 */
public class BusinessManagerApp extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        ThemeHelper.applySaved(this);
        AppLock.install(this);
        NotificationHelper.createChannels(this);
        // Daily reminder check at about 9 AM. WorkManager keeps it scheduled across reboots.
        ReminderScheduler.schedule(this);
    }
}
