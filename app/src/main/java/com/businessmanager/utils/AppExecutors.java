package com.businessmanager.utils;

import android.os.Handler;
import android.os.Looper;

import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Shared background threads. Room does not allow database work on the main (UI) thread,
 * so every insert/update/query that is not LiveData-based runs on {@link #diskIO()}.
 */
public final class AppExecutors {

    private static final ExecutorService DISK_IO = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private AppExecutors() {
    }

    /**
     * Single thread: financial writes run one after another in order,
     * which avoids two writes racing each other.
     */
    public static ExecutorService diskIO() {
        return DISK_IO;
    }

    public interface Callback<T> {
        void onResult(T result);
    }

    /**
     * Runs {@code work} on the database thread and delivers its result on the main thread.
     * Typical use from a ViewModel:
     * <pre>AppExecutors.run(() -> repository.saveSync(customer), result -> ...);</pre>
     */
    public static <T> void run(Callable<T> work, Callback<T> callback) {
        DISK_IO.execute(() -> {
            T result;
            try {
                result = work.call();
            } catch (Exception e) {
                throw new RuntimeException(e); // repositories never throw; this is a programming error
            }
            if (callback != null) {
                MAIN.post(() -> callback.onResult(result));
            }
        });
    }
}
