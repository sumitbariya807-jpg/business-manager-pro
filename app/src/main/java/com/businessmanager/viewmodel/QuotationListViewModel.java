package com.businessmanager.viewmodel;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;

import com.businessmanager.data.model.QuotationListItem;
import com.businessmanager.data.repository.QuotationRepository;
import com.businessmanager.utils.DateRange;
import com.businessmanager.utils.DateRangeUtils;

import java.time.LocalDate;
import java.util.List;

/** Quotation list with search, status filter and period filter. */
public class QuotationListViewModel extends AndroidViewModel {

    public enum Period { ALL, THIS_MONTH, LAST_MONTH, FINANCIAL_YEAR }

    /** Epoch-day bounds used for "All time". */
    static final long MIN_DAY = -100_000L, MAX_DAY = 1_000_000L;

    private final QuotationRepository repository;
    private final MediatorLiveData<List<QuotationListItem>> quotations = new MediatorLiveData<>();
    private LiveData<List<QuotationListItem>> source;

    private String query = "";
    /** "" = all, otherwise a QuotationStatus name. */
    private String status = "";
    private Period period = Period.ALL;

    public QuotationListViewModel(@NonNull Application app) {
        super(app);
        repository = new QuotationRepository(app);
        reload();
    }

    public LiveData<List<QuotationListItem>> getQuotations() {
        return quotations;
    }

    public String getQuery() {
        return query;
    }

    public String getStatus() {
        return status;
    }

    public Period getPeriod() {
        return period;
    }

    public boolean isFiltered() {
        return !query.isEmpty() || !status.isEmpty() || period != Period.ALL;
    }

    public void setQuery(String q) {
        String c = q == null ? "" : q.trim();
        if (!c.equals(query)) {
            query = c;
            reload();
        }
    }

    public void setStatus(String s) {
        if (!s.equals(status)) {
            status = s;
            reload();
        }
    }

    public void setPeriod(Period p) {
        if (p != period) {
            period = p;
            reload();
        }
    }

    private void reload() {
        long from = MIN_DAY, to = MAX_DAY;
        LocalDate today = LocalDate.now();
        DateRange r = null;
        if (period == Period.THIS_MONTH) r = DateRangeUtils.thisMonth(today);
        else if (period == Period.LAST_MONTH) r = DateRangeUtils.lastMonth(today);
        else if (period == Period.FINANCIAL_YEAR) r = DateRangeUtils.thisFinancialYear(today);
        if (r != null) {
            from = r.startEpochDay();
            to = r.endEpochDay();
        }
        if (source != null) quotations.removeSource(source);
        source = repository.observeList(query, status, from, to);
        quotations.addSource(source, quotations::setValue);
    }
}
