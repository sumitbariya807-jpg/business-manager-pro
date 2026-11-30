package com.businessmanager.viewmodel;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.businessmanager.data.repository.RepoResult;
import com.businessmanager.ui.common.SingleEvent;
import com.businessmanager.utils.AppExecutors;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.Callable;

/**
 * Small reusable ViewModel for simple edit screens: loads one record once, runs repository
 * actions on the database thread, and reports results once (survives rotation).
 */
public class RecordViewModel extends AndroidViewModel {

    public static final class Result {
        public final String tag;
        public final RepoResult<?> result;

        Result(String tag, RepoResult<?> result) {
            this.tag = tag;
            this.result = result;
        }
    }

    private final MutableLiveData<Object> record = new MutableLiveData<>();
    private final MutableLiveData<Boolean> busy = new MutableLiveData<>(false);
    private final MutableLiveData<SingleEvent<Result>> results = new MutableLiveData<>();
    /** Free storage for screen state that must survive rotation (picked ids, image paths ...). */
    public final Map<String, Object> state = new HashMap<>();
    private boolean started, filled;

    public RecordViewModel(@NonNull Application app) {
        super(app);
    }

    /** Loads once; later calls (after rotation) are ignored. */
    public void load(Callable<?> loader) {
        if (started) return;
        started = true;
        AppExecutors.run(loader, record::setValue);
    }

    @SuppressWarnings("unchecked")
    public <T> LiveData<T> getRecord() {
        return (LiveData<T>) (LiveData<?>) record;
    }

    public boolean isFilled() {
        return filled;
    }

    public void markFilled() {
        filled = true;
    }

    public LiveData<Boolean> isBusy() {
        return busy;
    }

    public LiveData<SingleEvent<Result>> getResults() {
        return results;
    }

    public void run(String tag, Callable<? extends RepoResult<?>> work) {
        if (Boolean.TRUE.equals(busy.getValue())) return;
        busy.setValue(true);
        AppExecutors.run(work, r -> {
            busy.setValue(false);
            results.setValue(new SingleEvent<>(new Result(tag, r)));
        });
    }
}
