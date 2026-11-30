package com.businessmanager.security;

import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.SystemClock;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.WorkerThread;
import androidx.biometric.BiometricManager;

/**
 * Optional PIN / fingerprint lock. When enabled, the app asks for the PIN on start and
 * whenever it comes back after being in the background longer than the chosen timeout.
 * Only a PBKDF2 hash of the PIN is stored (with its salt) in private app preferences.
 */
public final class AppLock {

    private static final String PREFS = "app_lock";
    private static final String KEY_HASH = "pin_hash", KEY_SALT = "pin_salt", KEY_ITER = "pin_iter",
            KEY_BIOMETRIC = "biometric", KEY_TIMEOUT = "timeout_sec", KEY_FAILS = "fails", KEY_LOCKOUT_UNTIL = "lockout_until";

    /** Timeout options in seconds, matching R.array / settings labels. */
    public static final int[] TIMEOUTS = {0, 30, 60, 300};

    private static boolean unlocked;
    private static long backgroundSince = -1;
    private static int startedActivities;

    private AppLock() {
    }

    private static SharedPreferences prefs(Context c) {
        return c.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static boolean isEnabled(Context c) {
        return prefs(c).contains(KEY_HASH);
    }

    @WorkerThread
    public static void setPin(Context c, String pin) {
        if (!PinHasher.isValidPin(pin)) throw new IllegalArgumentException("PIN must be 4 to 8 digits");
        byte[] salt = PinHasher.newSalt();
        byte[] hash = PinHasher.hash(pin, salt, PinHasher.ITERATIONS);
        prefs(c).edit().putString(KEY_SALT, PinHasher.toHex(salt)).putString(KEY_HASH, PinHasher.toHex(hash))
                .putInt(KEY_ITER, PinHasher.ITERATIONS).putInt(KEY_FAILS, 0).apply();
        unlocked = true;
    }

    public static void disable(Context c) {
        prefs(c).edit().clear().apply();
        unlocked = true;
    }

    /** Checks the PIN; after 5 wrong tries the lock waits 30 seconds per further try. */
    @WorkerThread
    public static boolean checkPin(Context c, String pin) {
        SharedPreferences p = prefs(c);
        if (lockoutRemainingMs(c) > 0) return false;
        boolean ok = PinHasher.verify(pin, PinHasher.fromHex(p.getString(KEY_SALT, null)),
                p.getInt(KEY_ITER, PinHasher.ITERATIONS), PinHasher.fromHex(p.getString(KEY_HASH, null)));
        if (ok) {
            p.edit().putInt(KEY_FAILS, 0).putLong(KEY_LOCKOUT_UNTIL, 0).apply();
            unlocked = true;
        } else {
            int fails = p.getInt(KEY_FAILS, 0) + 1;
            SharedPreferences.Editor e = p.edit().putInt(KEY_FAILS, fails);
            if (fails >= 5) e.putLong(KEY_LOCKOUT_UNTIL, System.currentTimeMillis() + 30_000L);
            e.apply();
        }
        return ok;
    }

    public static long lockoutRemainingMs(Context c) {
        return Math.max(0, prefs(c).getLong(KEY_LOCKOUT_UNTIL, 0) - System.currentTimeMillis());
    }

    public static boolean isBiometricEnabled(Context c) {
        return prefs(c).getBoolean(KEY_BIOMETRIC, false);
    }

    public static void setBiometricEnabled(Context c, boolean on) {
        prefs(c).edit().putBoolean(KEY_BIOMETRIC, on).apply();
    }

    public static boolean canUseBiometric(Context c) {
        BiometricManager m = BiometricManager.from(c);
        return m != null && m.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) == BiometricManager.BIOMETRIC_SUCCESS;
    }

    public static int getTimeoutSeconds(Context c) {
        return prefs(c).getInt(KEY_TIMEOUT, 30);
    }

    public static void setTimeoutSeconds(Context c, int s) {
        prefs(c).edit().putInt(KEY_TIMEOUT, s).apply();
    }

    public static void markUnlocked() {
        unlocked = true;
    }

    /** True when the lock screen must be shown now. */
    public static boolean needsUnlock(Context c) {
        return isEnabled(c) && !unlocked;
    }

    /** Tracks when the whole app goes to the background, to re-lock after the timeout. */
    public static void install(Application app) {
        app.registerActivityLifecycleCallbacks(new Application.ActivityLifecycleCallbacks() {
            @Override
            public void onActivityStarted(@NonNull Activity a) {
                if (startedActivities++ == 0 && backgroundSince >= 0) {
                    long away = SystemClock.elapsedRealtime() - backgroundSince;
                    if (away >= getTimeoutSeconds(a) * 1000L) unlocked = false;
                    backgroundSince = -1;
                }
            }

            @Override
            public void onActivityStopped(@NonNull Activity a) {
                if (--startedActivities == 0 && !a.isChangingConfigurations()) {
                    backgroundSince = SystemClock.elapsedRealtime();
                }
            }

            @Override public void onActivityCreated(@NonNull Activity a, @Nullable Bundle b) { }
            @Override public void onActivityResumed(@NonNull Activity a) { }
            @Override public void onActivityPaused(@NonNull Activity a) { }
            @Override public void onActivitySaveInstanceState(@NonNull Activity a, @NonNull Bundle b) { }
            @Override public void onActivityDestroyed(@NonNull Activity a) { }
        });
    }
}
