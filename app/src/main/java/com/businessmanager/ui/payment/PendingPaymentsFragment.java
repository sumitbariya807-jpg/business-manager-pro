package com.businessmanager.ui.payment;

import android.app.Application;
import android.os.Bundle;
import android.view.View;

import androidx.lifecycle.LiveData;
import androidx.navigation.fragment.NavHostFragment;

import com.businessmanager.R;
import com.businessmanager.adapters.SimpleRowAdapter;
import com.businessmanager.data.entity.InvoiceStatus;
import com.businessmanager.data.model.HistoryItem;
import com.businessmanager.data.model.InvoiceListItem;
import com.businessmanager.data.repository.InvoiceRepository;
import com.businessmanager.ui.common.BaseListFragment;
import com.businessmanager.ui.document.DocumentEditFragment;
import com.businessmanager.utils.Formatters;
import com.businessmanager.utils.InvoiceStatusCalculator;
import com.businessmanager.utils.MoneyUtils;
import com.businessmanager.utils.Periods;
import com.businessmanager.viewmodel.ListViewModel;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Pending payment tracker: every invoice with money to collect, overdue days, and filters
 * (all pending, due today, overdue, partially paid, upcoming, paid).
 */
public class PendingPaymentsFragment extends BaseListFragment<InvoiceListItem> {

    public static final String ARG_FILTER = "filter";
    public static final int ALL_PENDING = 0, DUE_TODAY = 1, OVERDUE = 2, PARTIAL = 3, UPCOMING = 4, PAID = 5;

    static LiveData<? extends List<?>> source(Application app, ListViewModel.Filters f) {
        return new InvoiceRepository(app).observeList(f.query, "", Periods.MIN_DAY, Periods.MAX_DAY);
    }

    /** In-memory filter: depends on today's date, so it is recalculated every time the screen opens. */
    static List<Object> filter(List<?> raw, ListViewModel.Filters f) {
        int filter = f.primary;
        long today = LocalDate.now().toEpochDay();
        List<InvoiceListItem> out = new ArrayList<>();
        for (Object o : raw) {
            InvoiceListItem i = (InvoiceListItem) o;
            boolean open = (i.status == InvoiceStatus.UNPAID || i.status == InvoiceStatus.PARTIALLY_PAID)
                    && i.balancePaise() > 0;
            boolean keep;
            switch (filter) {
                case DUE_TODAY: keep = open && i.dueDate == today; break;
                case OVERDUE: keep = open && i.dueDate < today; break;
                case PARTIAL: keep = open && i.amountPaidPaise > 0; break;
                case UPCOMING: keep = open && i.dueDate > today; break;
                case PAID: keep = i.status == InvoiceStatus.PAID; break;
                case ALL_PENDING:
                default: keep = open; break;
            }
            if (keep) out.add(i);
        }
        if (filter == PAID) out.sort(Comparator.comparingLong((InvoiceListItem i) -> i.invoiceDate).reversed());
        else out.sort(Comparator.comparingLong((InvoiceListItem i) -> i.dueDate).thenComparingLong(i -> i.id));
        return new ArrayList<>(out);
    }

    @Override
    protected SimpleRowAdapter<InvoiceListItem> createAdapter() {
        return new SimpleRowAdapter<>(i -> i.id,
                i -> i.invoiceNumber + i.status + i.totalPaise + i.amountPaidPaise + i.dueDate + LocalDate.now(),
                (i, row) -> {
                    long today = LocalDate.now().toEpochDay();
                    InvoiceStatus st = InvoiceStatusCalculator.effectiveStatus(i.status, i.totalPaise,
                            i.amountPaidPaise, i.dueDate, today);
                    String pill;
                    HistoryItem.Tone tone;
                    if (st == InvoiceStatus.PAID) {
                        pill = getString(R.string.paid_in_full);
                        tone = HistoryItem.Tone.POSITIVE;
                    } else if (i.dueDate < today) {
                        pill = getString(R.string.overdue_days, (int) (today - i.dueDate));
                        tone = HistoryItem.Tone.NEGATIVE;
                    } else if (i.dueDate == today) {
                        pill = getString(R.string.due_today);
                        tone = HistoryItem.Tone.WARNING;
                    } else {
                        pill = getString(R.string.due_in_days, (int) (i.dueDate - today));
                        tone = HistoryItem.Tone.INFO;
                    }
                    row.title(i.customerName)
                            .line2(i.invoiceNumber + " · " + Formatters.date(i.invoiceDate) + " · Due " + Formatters.date(i.dueDate))
                            .line3("Total " + MoneyUtils.format(i.totalPaise) + " · Received " + MoneyUtils.format(i.amountPaidPaise))
                            .amount(MoneyUtils.format(st == InvoiceStatus.PAID ? i.totalPaise : i.balancePaise()))
                            .amountLabel(st == InvoiceStatus.PAID ? getString(R.string.status_paid)
                                    : getString(R.string.label_balance).toLowerCase(Locale.ENGLISH))
                            .amountColor(tone == HistoryItem.Tone.NEGATIVE ? R.color.bm_negative : R.color.bm_on_surface)
                            .status(pill, tone);
                },
                i -> {
                    Bundle b = new Bundle();
                    b.putLong(DocumentEditFragment.ARG_INVOICE_ID, i.id);
                    NavHostFragment.findNavController(this).navigate(R.id.invoiceDetailFragment, b);
                });
    }

    @Override
    protected void configure(View view) {
        int preset = getArguments() != null ? getArguments().getInt(ARG_FILTER, ALL_PENDING) : ALL_PENDING;
        vm.init(PendingPaymentsFragment::source, PendingPaymentsFragment::filter, preset, 0, true, false, false);
        search(R.string.hint_search_invoices);
        primaryChips(new String[]{getString(R.string.filter_all_pending), getString(R.string.filter_due_today),
                getString(R.string.status_overdue), getString(R.string.filter_partially_paid),
                getString(R.string.filter_upcoming), getString(R.string.filter_paid)});
    }

    @Override
    protected void onList(List<InvoiceListItem> list) {
        long today = LocalDate.now().toEpochDay();
        long pending = 0, overdue = 0;
        for (InvoiceListItem i : list) {
            if (i.status == InvoiceStatus.PAID) continue;
            pending += i.balancePaise();
            if (i.dueDate < today) overdue += i.balancePaise();
        }
        String summary = list.isEmpty() || vm.getPrimary() == PAID ? ""
                : getString(R.string.pending_summary, list.size(), MoneyUtils.format(pending), MoneyUtils.format(overdue));
        showList(list, summary, R.drawable.ic_pending, R.string.empty_pending_title, R.string.empty_pending_body);
    }
}
