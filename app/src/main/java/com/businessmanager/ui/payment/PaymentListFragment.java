package com.businessmanager.ui.payment;

import android.app.Application;
import android.os.Bundle;
import android.view.View;

import androidx.lifecycle.LiveData;
import androidx.navigation.fragment.NavHostFragment;

import com.businessmanager.R;
import com.businessmanager.adapters.SimpleRowAdapter;
import com.businessmanager.data.entity.PaymentMode;
import com.businessmanager.data.model.HistoryItem;
import com.businessmanager.data.model.PaymentListItem;
import com.businessmanager.data.repository.PaymentRepository;
import com.businessmanager.ui.common.BaseListFragment;
import com.businessmanager.ui.common.Dropdowns;
import com.businessmanager.utils.Formatters;
import com.businessmanager.utils.MoneyUtils;
import com.businessmanager.utils.Periods;
import com.businessmanager.viewmodel.ListViewModel;

import java.time.LocalDate;
import java.util.List;

/** All payments received, filterable by mode and period, searchable. */
public class PaymentListFragment extends BaseListFragment<PaymentListItem> {

    /** Static (no reference to the screen) so the ViewModel can keep it safely. */
    static LiveData<? extends List<?>> source(Application app, ListViewModel.Filters f) {
        long[] r = Periods.range(f.secondary, LocalDate.now());
        String m = f.primary == 0 ? "" : PaymentMode.values()[f.primary - 1].name();
        return new PaymentRepository(app).observeList(f.query, m, r[0], r[1]);
    }

    @Override
    protected SimpleRowAdapter<PaymentListItem> createAdapter() {
        return new SimpleRowAdapter<>(p -> p.id,
                p -> p.receiptNumber + p.amountPaise + p.paymentDate + p.mode + p.invoiceNumber + p.customerName,
                (p, row) -> row.title(p.customerName)
                        .line2(p.receiptNumber + " · " + Formatters.date(p.paymentDate))
                        .line3((p.invoiceNumber != null ? "For " + p.invoiceNumber : getString(R.string.no_invoice_advance))
                                + (p.transactionReference != null ? " · Ref " + p.transactionReference : ""))
                        .amount("+ " + MoneyUtils.format(p.amountPaise))
                        .amountColor(R.color.bm_positive)
                        .status(Formatters.enumLabel(p.mode.name()), HistoryItem.Tone.POSITIVE),
                p -> {
                    Bundle b = new Bundle();
                    b.putLong(PaymentEditFragment.ARG_PAYMENT_ID, p.id);
                    NavHostFragment.findNavController(this).navigate(R.id.paymentEditFragment, b);
                });
    }

    @Override
    protected void configure(View view) {
        vm.init(PaymentListFragment::source, null, 0, Periods.THIS_MONTH, true, true, true);
        search(R.string.hint_search_payments);
        newButton(R.string.new_payment, () -> NavHostFragment.findNavController(this).navigate(R.id.paymentEditFragment));
        String[] modes = Dropdowns.enumLabels(PaymentMode.values());
        String[] chips = new String[modes.length + 1];
        chips[0] = getString(R.string.filter_all);
        System.arraycopy(modes, 0, chips, 1, modes.length);
        primaryChips(chips);
        secondaryChips(Periods.LABELS);
    }

    @Override
    protected void onList(List<PaymentListItem> list) {
        long total = 0;
        for (PaymentListItem p : list) total += p.amountPaise;
        boolean filtered = !vm.getQuery().isEmpty() || vm.getPrimary() != 0;
        showList(list, list.isEmpty() ? "" : getString(R.string.payment_count, list.size(), MoneyUtils.format(total)),
                R.drawable.ic_payment, filtered ? R.string.empty_payments_filtered : R.string.empty_payments_title,
                filtered ? 0 : R.string.empty_payments_body);
    }
}
