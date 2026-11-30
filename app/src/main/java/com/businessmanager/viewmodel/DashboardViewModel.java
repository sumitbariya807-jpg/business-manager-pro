package com.businessmanager.viewmodel;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;

import com.businessmanager.data.DevDataSeeder;
import com.businessmanager.data.database.AppDatabase;
import com.businessmanager.data.entity.BusinessProfile;
import com.businessmanager.data.repository.RepoResult;
import com.businessmanager.utils.AppExecutors;
import com.businessmanager.data.model.DashboardSummary;
import com.businessmanager.data.repository.DashboardRepository;
import com.businessmanager.data.repository.SettingsRepository;
import com.businessmanager.utils.DateRange;
import com.businessmanager.utils.DateRangeUtils;

import java.time.LocalDate;

/**
 * Holds dashboard state so it survives screen rotation.
 * The fragment changes the date filter; this class reloads the summary for that range.
 */
public class DashboardViewModel extends AndroidViewModel {

    /** Which filter chip is selected. */
    public enum Filter { TODAY, THIS_WEEK, THIS_MONTH, LAST_MONTH, FINANCIAL_YEAR, CALENDAR_YEAR, CUSTOM }

    private final DashboardRepository dashboardRepository;
    private final LiveData<BusinessProfile> profile;

    private final MutableLiveData<DateRange> selectedRange = new MutableLiveData<>();
    private final MediatorLiveData<DashboardSummary> summary = new MediatorLiveData<>();
    private LiveData<DashboardSummary> currentSource;
    private Filter currentFilter = Filter.THIS_MONTH;

    public DashboardViewModel(@NonNull Application application) {
        super(application);
        dashboardRepository = new DashboardRepository(application);
        profile = new SettingsRepository(application).observeProfile();

        // Whenever the range changes, swap in a fresh query result.
        summary.addSource(selectedRange, range -> {
            if (currentSource != null) {
                summary.removeSource(currentSource);
            }
            currentSource = dashboardRepository.loadSummary(range);
            summary.addSource(currentSource, summary::setValue);
        });

        selectFilter(Filter.THIS_MONTH);
    }

    public LiveData<DashboardSummary> getSummary() {
        return summary;
    }

    public LiveData<DateRange> getSelectedRange() {
        return selectedRange;
    }

    public LiveData<BusinessProfile> getProfile() {
        return profile;
    }

    public Filter getCurrentFilter() {
        return currentFilter;
    }

    public void selectFilter(Filter filter) {
        LocalDate today = LocalDate.now();
        DateRange range;
        switch (filter) {
            case TODAY:
                range = DateRangeUtils.today(today);
                break;
            case THIS_WEEK:
                range = DateRangeUtils.thisWeek(today);
                break;
            case LAST_MONTH:
                range = DateRangeUtils.lastMonth(today);
                break;
            case FINANCIAL_YEAR:
                range = DateRangeUtils.thisFinancialYear(today);
                break;
            case CALENDAR_YEAR:
                range = DateRangeUtils.thisCalendarYear(today);
                break;
            case CUSTOM:
                // Custom needs dates; use selectCustomRange(...)
                return;
            case THIS_MONTH:
            default:
                range = DateRangeUtils.thisMonth(today);
                break;
        }
        currentFilter = filter;
        selectedRange.setValue(range);
    }

    public void selectCustomRange(LocalDate start, LocalDate end) {
        currentFilter = Filter.CUSTOM;
        selectedRange.setValue(DateRangeUtils.custom(start, end));
    }

    /** Re-runs the calculation for the current range (e.g. after returning to the screen). */
    public void refresh() {
        DateRange range = selectedRange.getValue();
        if (range != null) {
            selectedRange.setValue(range);
        }
    }

    // ---------------------------------------------------------------- debug tools

    /** DEBUG BUILDS ONLY: loads sample records, then refreshes the dashboard. */
    public void loadSampleData(AppExecutors.Callback<RepoResult<String>> done) {
        AppDatabase db = AppDatabase.getInstance(getApplication());
        AppExecutors.run(() -> DevDataSeeder.seed(db, LocalDate.now()), result -> {
            refresh();
            done.onResult(result);
        });
    }

    /** DEBUG BUILDS ONLY: deletes all business records (keeps settings and profile). */
    public void deleteAllBusinessRecords(Runnable done) {
        AppDatabase db = AppDatabase.getInstance(getApplication());
        AppExecutors.run(() -> {
            DevDataSeeder.deleteAllBusinessRecords(db);
            return true;
        }, ignored -> {
            refresh();
            done.run();
        });
    }
}
