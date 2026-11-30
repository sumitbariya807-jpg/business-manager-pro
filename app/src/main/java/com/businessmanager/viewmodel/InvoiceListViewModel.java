package com.businessmanager.viewmodel;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;

import com.businessmanager.data.entity.InvoiceStatus;
import com.businessmanager.data.model.InvoiceListItem;
import com.businessmanager.data.repository.InvoiceRepository;
import com.businessmanager.utils.DateRange;
import com.businessmanager.utils.DateRangeUtils;
import com.businessmanager.utils.InvoiceStatusCalculator;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Invoices tab. Status filtering uses the EFFECTIVE status, so "Overdue" is always up to date. */
public class InvoiceListViewModel extends AndroidViewModel {

    /** Filter chip order: All, Unpaid, Partially paid, Overdue, Paid, Draft, Cancelled. */
    public static final InvoiceStatus[] STATUS_FILTERS = {null, InvoiceStatus.UNPAID, InvoiceStatus.PARTIALLY_PAID,
            InvoiceStatus.OVERDUE, InvoiceStatus.PAID, InvoiceStatus.DRAFT, InvoiceStatus.CANCELLED};

    private final InvoiceRepository repository;
    private final MediatorLiveData<List<InvoiceListItem>> invoices = new MediatorLiveData<>();
    private LiveData<List<InvoiceListItem>> source;
    private List<InvoiceListItem> lastRaw = new ArrayList<>();

    private String query = "";
    private int statusIndex = 0;
    private int periodIndex = 0; // 0 all, 1 this month, 2 last month, 3 FY

    public InvoiceListViewModel(@NonNull Application app) {
        super(app);
        repository = new InvoiceRepository(app);
        reload();
    }

    public LiveData<List<InvoiceListItem>> getInvoices() {
        return invoices;
    }

    public String getQuery() { return query; }
    public int getStatusIndex() { return statusIndex; }
    public int getPeriodIndex() { return periodIndex; }

    public boolean isFiltered() {
        return !query.isEmpty() || statusIndex != 0 || periodIndex != 0;
    }

    public void setQuery(String q) {
        String c = q == null ? "" : q.trim();
        if (!c.equals(query)) { query = c; reload(); }
    }

    public void setStatusIndex(int i) {
        if (i != statusIndex) { statusIndex = i; publish(); }
    }

    public void setPeriodIndex(int i) {
        if (i != periodIndex) { periodIndex = i; reload(); }
    }

    private void reload() {
        long from = -100_000L, to = 1_000_000L;
        LocalDate today = LocalDate.now();
        DateRange r = periodIndex == 1 ? DateRangeUtils.thisMonth(today)
                : periodIndex == 2 ? DateRangeUtils.lastMonth(today)
                : periodIndex == 3 ? DateRangeUtils.thisFinancialYear(today) : null;
        if (r != null) { from = r.startEpochDay(); to = r.endEpochDay(); }
        if (source != null) invoices.removeSource(source);
        source = repository.observeList(query, "", from, to);
        invoices.addSource(source, list -> {
            lastRaw = list == null ? new ArrayList<>() : list;
            publish();
        });
    }

    private void publish() {
        InvoiceStatus want = STATUS_FILTERS[statusIndex];
        long today = LocalDate.now().toEpochDay();
        List<InvoiceListItem> out = new ArrayList<>();
        for (InvoiceListItem i : lastRaw) {
            if (want == null || effective(i, today) == want) out.add(i);
        }
        invoices.setValue(out);
    }

    public static InvoiceStatus effective(InvoiceListItem i, long today) {
        return InvoiceStatusCalculator.effectiveStatus(i.status, i.totalPaise, i.amountPaidPaise, i.dueDate, today);
    }
}
