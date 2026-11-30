package com.businessmanager.ui.purchase;

import android.app.Application;
import android.os.Bundle;
import android.view.View;

import androidx.lifecycle.LiveData;
import androidx.navigation.fragment.NavHostFragment;

import com.businessmanager.R;
import com.businessmanager.adapters.SimpleRowAdapter;
import com.businessmanager.data.database.AppDatabase;
import com.businessmanager.data.model.HistoryItem;
import com.businessmanager.data.model.SupplierSummary;
import com.businessmanager.ui.common.BaseListFragment;
import com.businessmanager.utils.MoneyUtils;
import com.businessmanager.viewmodel.ListViewModel;

import java.util.List;

/** Suppliers with what was bought from each and how much is still payable. */
public class SupplierListFragment extends BaseListFragment<SupplierSummary> {

    static LiveData<? extends List<?>> source(Application app, ListViewModel.Filters f) {
        return AppDatabase.getInstance(app).supplierDao().observeSummaries(f.query.trim());
    }

    @Override
    protected SimpleRowAdapter<SupplierSummary> createAdapter() {
        return new SimpleRowAdapter<>(
                s -> "s" + s.id,
                s -> s.name + s.phone + s.totalPurchasedPaise + s.payablePaise,
                (s, row) -> row.title(s.name)
                        .line2(s.phone)
                        .line3(getString(R.string.supplier_totals, MoneyUtils.format(s.totalPurchasedPaise),
                                MoneyUtils.format(s.payablePaise)))
                        .amount(s.payablePaise > 0 ? MoneyUtils.format(s.payablePaise) : null)
                        .amountColor(R.color.bm_warning)
                        .status(null, HistoryItem.Tone.NEUTRAL),
                s -> {
                    Bundle b = new Bundle();
                    b.putLong(SupplierEditFragment.ARG_SUPPLIER_ID, s.id);
                    NavHostFragment.findNavController(this).navigate(R.id.supplierEditFragment, b);
                });
    }

    @Override
    protected void configure(View view) {
        vm.init(SupplierListFragment::source, null, 0, 0, true, true, true);
        search(R.string.hint_search_suppliers);
        newButton(R.string.add_supplier, () -> NavHostFragment.findNavController(this).navigate(R.id.supplierEditFragment));
    }

    @Override
    protected void onList(List<SupplierSummary> list) {
        long payable = 0;
        for (SupplierSummary s : list) payable += s.payablePaise;
        showList(list, list.isEmpty() ? "" : list.size() + " suppliers · payable " + MoneyUtils.format(payable),
                R.drawable.ic_expense, R.string.empty_suppliers_title, R.string.empty_suppliers_body);
    }
}
