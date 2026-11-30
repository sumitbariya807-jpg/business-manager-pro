package com.businessmanager.ui.dashboard;

import android.content.pm.ApplicationInfo;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.core.content.ContextCompat;
import androidx.core.util.Pair;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.businessmanager.R;
import com.businessmanager.data.entity.BusinessProfile;
import com.businessmanager.data.model.DashboardSummary;
import com.businessmanager.data.model.MonthlyPoint;
import com.businessmanager.data.model.RecentItem;
import com.businessmanager.utils.DateRange;
import com.businessmanager.utils.MoneyUtils;
import com.businessmanager.viewmodel.DashboardViewModel;
import com.github.mikephil.charting.charts.BarChart;
import com.github.mikephil.charting.components.Legend;
import com.github.mikephil.charting.components.XAxis;
import com.github.mikephil.charting.data.BarData;
import com.github.mikephil.charting.data.BarDataSet;
import com.github.mikephil.charting.data.BarEntry;
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.datepicker.MaterialDatePicker;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

public class DashboardFragment extends Fragment {

    private DashboardViewModel viewModel;

    private TextView tvBusinessName;
    private TextView tvPeriod;
    private ChipGroup chipGroup;
    private View cardRevenue, cardReceived, cardPending, cardExpenses, cardPurchases, cardNet;
    private View countQuotations, countInvoices, countPending, countOverdue;
    private BarChart chart;
    private LinearLayout listPayments, listExpenses, listPurchases, listTopCustomers;

    /** Prevents the chip listener from re-firing while we restore the checked chip. */
    private boolean suppressChipEvents = false;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_dashboard, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        viewModel = new ViewModelProvider(this).get(DashboardViewModel.class);

        bindViews(view);
        setupStaticCards();
        setupChart();
        setupFilters();

        viewModel.getProfile().observe(getViewLifecycleOwner(), this::renderProfile);
        setupDebugTools();
        viewModel.getSelectedRange().observe(getViewLifecycleOwner(), this::renderRange);
        viewModel.getSummary().observe(getViewLifecycleOwner(), this::renderSummary);
    }

    @Override
    public void onResume() {
        super.onResume();
        // Pick up any records added on other screens.
        viewModel.refresh();
    }

    private void bindViews(View v) {
        tvBusinessName = v.findViewById(R.id.tv_business_name);
        tvPeriod = v.findViewById(R.id.tv_period);
        chipGroup = v.findViewById(R.id.chip_group_filter);
        cardRevenue = v.findViewById(R.id.card_revenue);
        cardReceived = v.findViewById(R.id.card_received);
        cardPending = v.findViewById(R.id.card_pending);
        cardExpenses = v.findViewById(R.id.card_expenses);
        cardPurchases = v.findViewById(R.id.card_purchases);
        cardNet = v.findViewById(R.id.card_net);
        countQuotations = v.findViewById(R.id.count_quotations);
        countInvoices = v.findViewById(R.id.count_invoices);
        countPending = v.findViewById(R.id.count_pending);
        countOverdue = v.findViewById(R.id.count_overdue);
        chart = v.findViewById(R.id.chart_income_expense);
        listPayments = v.findViewById(R.id.list_recent_payments);
        listExpenses = v.findViewById(R.id.list_recent_expenses);
        listPurchases = v.findViewById(R.id.list_recent_purchases);
        listTopCustomers = v.findViewById(R.id.list_top_customers);
    }

    private void setupStaticCards() {
        initCard(cardRevenue, R.string.stat_total_revenue, R.drawable.ic_revenue);
        initCard(cardReceived, R.string.stat_payments_received, R.drawable.ic_received);
        initCard(cardPending, R.string.stat_pending_payments, R.drawable.ic_pending);
        initCard(cardExpenses, R.string.stat_total_expenses, R.drawable.ic_expense);
        initCard(cardPurchases, R.string.stat_total_purchases, R.drawable.ic_purchase);
        initCard(cardNet, R.string.stat_net_profit, R.drawable.ic_trending_up);

        initCount(countQuotations, R.string.count_quotations_month);
        initCount(countInvoices, R.string.count_invoices_month);
        initCount(countPending, R.string.count_pending_invoices);
        initCount(countOverdue, R.string.count_overdue);

        // Tapping a card opens the screen behind the number.
        cardRevenue.setOnClickListener(v -> tab(R.id.navigation_invoices));
        cardReceived.setOnClickListener(v -> androidx.navigation.fragment.NavHostFragment.findNavController(this)
                .navigate(R.id.paymentListFragment));
        cardPending.setOnClickListener(v -> pending(com.businessmanager.ui.payment.PendingPaymentsFragment.ALL_PENDING));
        cardExpenses.setOnClickListener(v -> tab(R.id.navigation_expenses));
        cardPurchases.setOnClickListener(v -> tab(R.id.navigation_expenses));
        cardNet.setOnClickListener(v -> tab(R.id.navigation_reports));
        countQuotations.setOnClickListener(v -> tab(R.id.navigation_quotations));
        countInvoices.setOnClickListener(v -> tab(R.id.navigation_invoices));
        countPending.setOnClickListener(v -> pending(com.businessmanager.ui.payment.PendingPaymentsFragment.ALL_PENDING));
        countOverdue.setOnClickListener(v -> pending(com.businessmanager.ui.payment.PendingPaymentsFragment.OVERDUE));
    }

    private void tab(int menuId) {
        if (getActivity() instanceof com.businessmanager.MainActivity) {
            ((com.businessmanager.MainActivity) getActivity()).selectTab(menuId);
        }
    }

    private void pending(int filter) {
        Bundle b = new Bundle();
        b.putInt(com.businessmanager.ui.payment.PendingPaymentsFragment.ARG_FILTER, filter);
        androidx.navigation.fragment.NavHostFragment.findNavController(this).navigate(R.id.pendingPaymentsFragment, b);
    }

    private void initCard(View card, @StringRes int label, @DrawableRes int icon) {
        ((TextView) card.findViewById(R.id.stat_label)).setText(label);
        ((ImageView) card.findViewById(R.id.stat_icon)).setImageResource(icon);
    }

    private void initCount(View tile, @StringRes int label) {
        ((TextView) tile.findViewById(R.id.count_label)).setText(label);
    }

    private void setupFilters() {
        chipGroup.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (suppressChipEvents || checkedIds.isEmpty()) {
                return;
            }
            int id = checkedIds.get(0);
            if (id == R.id.chip_today) {
                viewModel.selectFilter(DashboardViewModel.Filter.TODAY);
            } else if (id == R.id.chip_week) {
                viewModel.selectFilter(DashboardViewModel.Filter.THIS_WEEK);
            } else if (id == R.id.chip_month) {
                viewModel.selectFilter(DashboardViewModel.Filter.THIS_MONTH);
            } else if (id == R.id.chip_last_month) {
                viewModel.selectFilter(DashboardViewModel.Filter.LAST_MONTH);
            } else if (id == R.id.chip_fy) {
                viewModel.selectFilter(DashboardViewModel.Filter.FINANCIAL_YEAR);
            } else if (id == R.id.chip_cy) {
                viewModel.selectFilter(DashboardViewModel.Filter.CALENDAR_YEAR);
            } else if (id == R.id.chip_custom) {
                showCustomRangePicker();
            }
        });
        // Re-tapping "Custom Range" when it is already selected opens the picker again.
        View customChip = chipGroup.findViewById(R.id.chip_custom);
        customChip.setOnClickListener(v -> {
            if (viewModel.getCurrentFilter() == DashboardViewModel.Filter.CUSTOM) {
                showCustomRangePicker();
            }
        });
        restoreCheckedChip();
    }

    private void showCustomRangePicker() {
        MaterialDatePicker<Pair<Long, Long>> picker = MaterialDatePicker.Builder.dateRangePicker()
                .setTitleText(R.string.pick_date_range)
                .build();
        picker.addOnPositiveButtonClickListener(selection -> {
            if (selection == null || selection.first == null || selection.second == null) {
                restoreCheckedChip();
                return;
            }
            // MaterialDatePicker returns UTC midnight for each picked day.
            LocalDate start = Instant.ofEpochMilli(selection.first).atZone(ZoneOffset.UTC).toLocalDate();
            LocalDate end = Instant.ofEpochMilli(selection.second).atZone(ZoneOffset.UTC).toLocalDate();
            viewModel.selectCustomRange(start, end);
        });
        // Cancelled: go back to whichever chip was active before.
        picker.addOnNegativeButtonClickListener(v -> restoreCheckedChip());
        picker.addOnCancelListener(d -> restoreCheckedChip());
        picker.show(getChildFragmentManager(), "date_range_picker");
    }

    private void restoreCheckedChip() {
        int id;
        switch (viewModel.getCurrentFilter()) {
            case TODAY: id = R.id.chip_today; break;
            case THIS_WEEK: id = R.id.chip_week; break;
            case LAST_MONTH: id = R.id.chip_last_month; break;
            case FINANCIAL_YEAR: id = R.id.chip_fy; break;
            case CALENDAR_YEAR: id = R.id.chip_cy; break;
            case CUSTOM: id = R.id.chip_custom; break;
            case THIS_MONTH:
            default: id = R.id.chip_month; break;
        }
        suppressChipEvents = true;
        chipGroup.check(id);
        suppressChipEvents = false;
    }

    private void setupChart() {
        chart.getDescription().setEnabled(false);
        chart.setNoDataText(getString(R.string.empty_chart));
        chart.setNoDataTextColor(ContextCompat.getColor(requireContext(), R.color.bm_text_secondary));
        chart.setPinchZoom(false);
        chart.setDoubleTapToZoomEnabled(false);
        chart.setScaleEnabled(false);
        chart.getAxisRight().setEnabled(false);
        int textColor = ContextCompat.getColor(requireContext(), R.color.bm_text_secondary);
        chart.getAxisLeft().setTextColor(textColor);
        chart.getAxisLeft().setAxisMinimum(0f);
        XAxis x = chart.getXAxis();
        x.setPosition(XAxis.XAxisPosition.BOTTOM);
        x.setDrawGridLines(false);
        x.setGranularity(1f);
        x.setCenterAxisLabels(true);
        x.setTextColor(textColor);
        Legend legend = chart.getLegend();
        legend.setTextColor(textColor);
        legend.setVerticalAlignment(Legend.LegendVerticalAlignment.TOP);
        legend.setHorizontalAlignment(Legend.LegendHorizontalAlignment.RIGHT);
    }

    /**
     * Debug builds only: long-press the title to load or delete sample data.
     * Release builds (the app you use for real business) never show this.
     */
    private void setupDebugTools() {
        boolean debuggable = (requireContext().getApplicationInfo().flags & ApplicationInfo.FLAG_DEBUGGABLE) != 0;
        if (!debuggable) return;
        tvBusinessName.setOnLongClickListener(v -> {
            new MaterialAlertDialogBuilder(requireContext())
                    .setTitle("Developer tools")
                    .setItems(new CharSequence[]{"Load sample data", "Delete ALL business records"}, (d, which) -> {
                        if (which == 0) {
                            viewModel.loadSampleData(result -> toast(result.isOk() ? result.data : result.message));
                        } else {
                            confirmDeleteAll();
                        }
                    })
                    .show();
            return true;
        });
    }

    private void confirmDeleteAll() {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Delete all business records?")
                .setMessage("Customers, quotations, invoices, payments, expenses, purchases and inventory "
                        + "will be permanently deleted. Settings and business profile are kept.")
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton("Delete", (d, w) -> viewModel.deleteAllBusinessRecords(() ->
                        toast("All business records deleted")))
                .show();
    }

    /** Safe toast: ignored if the screen was closed before the background work finished. */
    private void toast(String message) {
        if (isAdded() && getContext() != null) {
            Toast.makeText(getContext(), message, Toast.LENGTH_LONG).show();
        }
    }

    // ---------------------------------------------------------------- rendering

    private void renderProfile(@Nullable BusinessProfile profile) {
        if (profile != null && !profile.businessName.trim().isEmpty()) {
            tvBusinessName.setText(profile.businessName);
        } else {
            tvBusinessName.setText(R.string.dashboard_greeting);
        }
    }

    private void renderRange(@Nullable DateRange range) {
        if (range == null) return;
        tvPeriod.setText(getString(R.string.dashboard_period, range.toString()));
        restoreCheckedChip();
    }

    private void renderSummary(@Nullable DashboardSummary s) {
        if (s == null) return;

        setCardValue(cardRevenue, s.totalRevenuePaise);
        setCardValue(cardReceived, s.paymentsReceivedPaise);
        setCardValue(cardPending, s.pendingPaymentsPaise);
        setCardValue(cardExpenses, s.totalExpensesPaise);
        setCardValue(cardPurchases, s.totalPurchasesPaise);
        renderNetCard(s);

        setCount(countQuotations, s.quotationsThisMonth);
        setCount(countInvoices, s.invoicesThisMonth);
        setCount(countPending, s.pendingInvoices);
        setCount(countOverdue, s.overduePayments);

        renderList(listPayments, s.recentPayments, R.string.empty_recent_payments);
        renderList(listExpenses, s.recentExpenses, R.string.empty_recent_expenses);
        renderList(listPurchases, s.recentPurchases, R.string.empty_recent_purchases);
        renderList(listTopCustomers, s.topCustomers, R.string.empty_top_customers);

        renderChart(s.monthly);
    }

    private void setCardValue(View card, long paise) {
        ((TextView) card.findViewById(R.id.stat_value)).setText(MoneyUtils.format(paise));
    }

    private void setCount(View tile, int count) {
        ((TextView) tile.findViewById(R.id.count_value)).setText(String.valueOf(count));
    }

    /** One card that reads "Net Profit" (green) or "Net Loss" (red, amount shown positive). */
    private void renderNetCard(DashboardSummary s) {
        TextView label = cardNet.findViewById(R.id.stat_label);
        TextView value = cardNet.findViewById(R.id.stat_value);
        ImageView icon = cardNet.findViewById(R.id.stat_icon);
        if (s.isLoss()) {
            label.setText(R.string.stat_net_loss);
            value.setText(MoneyUtils.format(-s.netPaise));
            value.setTextColor(ContextCompat.getColor(requireContext(), R.color.bm_negative));
            icon.setImageResource(R.drawable.ic_trending_down);
        } else {
            label.setText(R.string.stat_net_profit);
            value.setText(MoneyUtils.format(s.netPaise));
            value.setTextColor(ContextCompat.getColor(requireContext(),
                    s.netPaise > 0 ? R.color.bm_positive : R.color.bm_on_surface));
            icon.setImageResource(R.drawable.ic_trending_up);
        }
    }

    private void renderList(LinearLayout container, List<RecentItem> items, @StringRes int emptyText) {
        container.removeAllViews();
        LayoutInflater inflater = LayoutInflater.from(requireContext());
        if (items.isEmpty()) {
            TextView empty = (TextView) inflater.inflate(R.layout.layout_empty_text, container, false);
            empty.setText(emptyText);
            container.addView(empty);
            return;
        }
        for (RecentItem item : items) {
            View row = inflater.inflate(R.layout.layout_list_row, container, false);
            ((TextView) row.findViewById(R.id.row_title)).setText(item.title);
            ((TextView) row.findViewById(R.id.row_subtitle)).setText(item.subtitle);
            ((TextView) row.findViewById(R.id.row_amount)).setText(MoneyUtils.format(item.amountPaise));
            container.addView(row);
        }
    }

    private void renderChart(List<MonthlyPoint> points) {
        if (points.isEmpty()) {
            chart.clear(); // shows the "no data" text
            return;
        }
        List<BarEntry> income = new ArrayList<>();
        List<BarEntry> expense = new ArrayList<>();
        List<String> labels = new ArrayList<>();
        for (int i = 0; i < points.size(); i++) {
            MonthlyPoint p = points.get(i);
            // Chart values are display-only, so converting to rupees as float is acceptable here.
            // All real calculations stay in paise (long).
            income.add(new BarEntry(i, p.incomePaise / 100f));
            expense.add(new BarEntry(i, p.expensePaise / 100f));
            labels.add(p.label);
        }
        BarDataSet incomeSet = new BarDataSet(income, getString(R.string.legend_income));
        incomeSet.setColor(ContextCompat.getColor(requireContext(), R.color.bm_chart_income));
        incomeSet.setDrawValues(false);
        BarDataSet expenseSet = new BarDataSet(expense, getString(R.string.legend_expenses));
        expenseSet.setColor(ContextCompat.getColor(requireContext(), R.color.bm_chart_expense));
        expenseSet.setDrawValues(false);

        // groupSpace + (barSpace + barWidth) * 2 = 1.0  ->  each month occupies exactly 1 x-unit
        float groupSpace = 0.3f, barSpace = 0.05f, barWidth = 0.3f;
        BarData data = new BarData(incomeSet, expenseSet);
        data.setBarWidth(barWidth);
        chart.setData(data);
        chart.getXAxis().setValueFormatter(new IndexAxisValueFormatter(labels));
        chart.getXAxis().setAxisMinimum(0f);
        chart.getXAxis().setAxisMaximum(points.size());
        chart.groupBars(0f, groupSpace, barSpace);
        chart.invalidate();
    }
}
