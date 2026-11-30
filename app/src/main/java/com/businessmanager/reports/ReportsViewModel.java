package com.businessmanager.reports;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.businessmanager.utils.AppExecutors;

import java.time.LocalDate;

/** Holds the chosen period and its report; recalculated whenever the screen is shown. */
public class ReportsViewModel extends AndroidViewModel {

    private final ReportsRepository repo;
    private final MutableLiveData<ReportData> report = new MutableLiveData<>();
    private final MutableLiveData<Boolean> loading = new MutableLiveData<>(false);
    private int period = ReportPeriods.THIS_FY;
    private int generation;

    public ReportsViewModel(@NonNull Application app) {
        super(app);
        repo = new ReportsRepository(app);
    }

    public LiveData<ReportData> getReport() {
        return report;
    }

    public LiveData<Boolean> isLoading() {
        return loading;
    }

    public int getPeriod() {
        return period;
    }

    public void setPeriod(int p) {
        if (p == period && report.getValue() != null) return;
        period = p;
        reload();
    }

    public void reload() {
        int gen = ++generation;
        int p = period;
        loading.setValue(true);
        AppExecutors.run(() -> repo.loadSync(p, LocalDate.now()), data -> {
            if (gen != generation) return; // a newer request is running
            loading.setValue(false);
            report.setValue(data);
        });
    }
}
