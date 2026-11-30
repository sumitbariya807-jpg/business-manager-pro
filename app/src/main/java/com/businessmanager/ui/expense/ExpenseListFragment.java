package com.businessmanager.ui.expense;

import android.app.Application;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.TextView;

import androidx.lifecycle.LiveData;
import androidx.navigation.fragment.NavHostFragment;

import com.businessmanager.R;
import com.businessmanager.adapters.SimpleRowAdapter;
import com.businessmanager.data.entity.AccountingType;
import com.businessmanager.data.entity.Expense;
import com.businessmanager.data.entity.ExpenseCategory;
import com.businessmanager.data.entity.Purchase;
import com.businessmanager.data.entity.PurchaseCategory;
import com.businessmanager.data.model.CategoryTotal;
import com.businessmanager.data.model.HistoryItem;
import com.businessmanager.data.repository.ExpenseRepository;
import com.businessmanager.data.repository.PurchaseRepository;
import com.businessmanager.ui.common.BaseListFragment;
import com.businessmanager.ui.common.Charts;
import com.businessmanager.ui.common.Dropdowns;
import com.businessmanager.utils.Formatters;
import com.businessmanager.utils.MoneyUtils;
import com.businessmanager.utils.Periods;
import com.businessmanager.utils.QuantityUtils;
import com.businessmanager.viewmodel.ListViewModel;
import com.github.mikephil.charting.charts.PieChart;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Expenses tab: switch between Expenses and Purchases, filter by period and category,
 * see a pie chart of where the money went, and open any record to edit it.
 */
public class ExpenseListFragment extends BaseListFragment<Object> {

    private static final int EXPENSES = 0, PURCHASES = 1;

    private PieChart pie;
    private TextView headerEmpty, chartTitle;
    private MaterialAutoCompleteTextView categoryFilter;
    private MaterialButton btnNew;

    static LiveData<? extends List<?>> source(Application app, ListViewModel.Filters f) {
        long[] r = Periods.range(f.secondary, LocalDate.now());
        if (f.primary == PURCHASES) {
            String cat = f.extra < 0 ? "" : PurchaseCategory.values()[f.extra].name();
            return new PurchaseRepository(app).observeList(r[0], r[1], cat, f.query);
        }
        String cat = f.extra < 0 ? "" : ExpenseCategory.values()[f.extra].name();
        return new ExpenseRepository(app).observeList(r[0], r[1], cat, f.query);
    }

    @Override
    protected SimpleRowAdapter<Object> createAdapter() {
        return new SimpleRowAdapter<>(
                o -> (o instanceof Expense ? "e" + ((Expense) o).id : "p" + ((Purchase) o).id),
                o -> o instanceof Expense ? expenseKey((Expense) o) : purchaseKey((Purchase) o),
                (o, row) -> {
                    if (o instanceof Expense) {
                        Expense e = (Expense) o;
                        row.title(e.title)
                                .line2(Formatters.enumLabel(e.category.name()) + " · " + Formatters.date(e.expenseDate)
                                        + " · " + Formatters.enumLabel(e.paymentMode.name()))
                                .line3(join(e.vendorName, e.receiptUri != null ? "📎 " + getString(R.string.receipt_attached) : null))
                                .amount(MoneyUtils.format(e.amountPaise))
                                .status(null, HistoryItem.Tone.NEUTRAL);
                    } else {
                        Purchase p = (Purchase) o;
                        HistoryItem.Tone tone = p.accountingType == AccountingType.ASSET ? HistoryItem.Tone.INFO
                                : p.accountingType == AccountingType.JOB_MATERIAL ? HistoryItem.Tone.WARNING : HistoryItem.Tone.NEUTRAL;
                        row.title(p.itemName)
                                .line2(Formatters.enumLabel(p.category.name()) + " · " + Formatters.date(p.purchaseDate)
                                        + (p.vendorName != null ? " · " + p.vendorName : ""))
                                .line3(QuantityUtils.formatMilliGrouped(p.quantityMilli) + " " + p.unit + " × "
                                        + MoneyUtils.format(p.ratePaise)
                                        + (p.payablePaise() > 0 ? " · payable " + MoneyUtils.format(p.payablePaise()) : ""))
                                .amount(MoneyUtils.format(p.totalPaise))
                                .amountColor(p.payablePaise() > 0 ? R.color.bm_warning : R.color.bm_on_surface)
                                .status(Formatters.enumLabel(p.accountingType.name()), tone);
                    }
                },
                o -> {
                    Bundle b = new Bundle();
                    if (o instanceof Expense) {
                        b.putLong(ExpenseEditFragment.ARG_EXPENSE_ID, ((Expense) o).id);
                        NavHostFragment.findNavController(this).navigate(R.id.expenseEditFragment, b);
                    } else {
                        b.putLong(com.businessmanager.ui.purchase.PurchaseEditFragment.ARG_PURCHASE_ID, ((Purchase) o).id);
                        NavHostFragment.findNavController(this).navigate(R.id.purchaseEditFragment, b);
                    }
                });
    }

    private static String expenseKey(Expense e) {
        return e.title + e.amountPaise + e.expenseDate + e.category + e.vendorName + e.receiptUri;
    }

    private static String purchaseKey(Purchase p) {
        return p.itemName + p.totalPaise + p.amountPaidPaise + p.purchaseDate + p.accountingType + p.vendorName;
    }

    private static String join(String a, String b) {
        if (a == null) return b;
        if (b == null) return a;
        return a + " · " + b;
    }

    @Override
    protected void configure(View view) {
        vm.init(ExpenseListFragment::source, null, EXPENSES, Periods.THIS_MONTH, true, true, true);
        search(vm.getPrimary() == PURCHASES ? R.string.hint_search_purchases : R.string.hint_search_expenses);
        newButton(vm.getPrimary() == PURCHASES ? R.string.add_purchase : R.string.add_expense, () ->
                NavHostFragment.findNavController(this).navigate(vm.getPrimary() == PURCHASES
                        ? R.id.purchaseEditFragment : R.id.expenseEditFragment));
        btnNew = view.findViewById(R.id.btn_new);
        view.findViewById(R.id.scroll_primary).setVisibility(View.VISIBLE);
        com.businessmanager.ui.common.ChipHelper.setup(view.findViewById(R.id.chips_primary),
                new String[]{getString(R.string.mode_expenses), getString(R.string.mode_purchases)}, vm.getPrimary(), mode -> {
                    if (mode == vm.getPrimary()) return;
                    vm.setExtra(-1);
                    vm.setPrimary(mode);
                    btnNew.setText(mode == PURCHASES ? R.string.add_purchase : R.string.add_expense);
                    bindCategories();
                });
        secondaryChips(Periods.LABELS);

        View h = LayoutInflater.from(requireContext()).inflate(R.layout.header_expenses, null, false);
        pie = h.findViewById(R.id.pie_chart);
        headerEmpty = h.findViewById(R.id.tv_header_empty);
        chartTitle = h.findViewById(R.id.tv_chart_title);
        categoryFilter = h.findViewById(R.id.ac_category_filter);
        Charts.stylePie(pie, requireContext());
        header(h);
        bindCategories();
    }

    private void bindCategories() {
        List<String> labels = new ArrayList<>();
        labels.add(getString(R.string.all_categories));
        Enum<?>[] values = vm.getPrimary() == PURCHASES ? PurchaseCategory.values() : ExpenseCategory.values();
        for (Enum<?> e : values) labels.add(Formatters.enumLabel(e.name()));
        List<Integer> idx = new ArrayList<>();
        for (int i = -1; i < values.length; i++) idx.add(i);
        Dropdowns.bind(categoryFilter, idx, i -> labels.get(i + 1), vm::setExtra);
        categoryFilter.setText(labels.get(vm.getExtra() + 1), false);
        chartTitle.setText(vm.getPrimary() == PURCHASES ? R.string.mode_purchases : R.string.chart_expenses_title);
    }

    @Override
    protected void onList(List<Object> list) {
        Map<String, Long> byCategory = new LinkedHashMap<>();
        long total = 0, payable = 0;
        for (Object o : list) {
            String cat;
            long amount;
            if (o instanceof Expense) {
                cat = ((Expense) o).category.name();
                amount = ((Expense) o).amountPaise;
            } else {
                Purchase p = (Purchase) o;
                cat = p.category.name();
                amount = p.totalPaise;
                payable += p.payablePaise();
            }
            total += amount;
            Long prev = byCategory.get(cat);
            byCategory.put(cat, (prev == null ? 0 : prev) + amount);
        }
        List<CategoryTotal> totals = new ArrayList<>();
        for (Map.Entry<String, Long> e : byCategory.entrySet()) {
            CategoryTotal t = new CategoryTotal();
            t.category = e.getKey();
            t.totalPaise = e.getValue();
            totals.add(t);
        }
        totals.sort((a, b) -> Long.compare(b.totalPaise, a.totalPaise));
        Charts.fillPie(pie, totals, MoneyUtils.format(total));
        boolean purchases = vm.getPrimary() == PURCHASES;
        headerEmpty.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
        headerEmpty.setText(purchases ? R.string.empty_purchases_period : R.string.empty_expenses_period);
        String summary = list.isEmpty() ? "" : purchases
                ? getString(R.string.purchase_summary, list.size(), MoneyUtils.format(total), MoneyUtils.format(payable))
                : getString(R.string.expense_summary, list.size(), MoneyUtils.format(total));
        showList(list, summary, R.drawable.ic_expense, R.string.empty_expenses_title, R.string.empty_expenses_body);
    }
}
