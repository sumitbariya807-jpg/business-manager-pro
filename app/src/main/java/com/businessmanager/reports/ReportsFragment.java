package com.businessmanager.reports;

import android.app.Application;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.ColorRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.businessmanager.R;
import com.businessmanager.data.database.AppDatabase;
import com.businessmanager.data.entity.BusinessProfile;
import com.businessmanager.data.model.CategoryTotal;
import com.businessmanager.data.model.CustomerReportRow;
import com.businessmanager.data.repository.RepoResult;
import com.businessmanager.pdf.PdfFiles;
import com.businessmanager.pdf.PdfService;
import com.businessmanager.ui.common.ChipHelper;
import com.businessmanager.ui.common.Charts;
import com.businessmanager.ui.common.PdfFlow;
import com.businessmanager.utils.AppExecutors;
import com.businessmanager.utils.FileShare;
import com.businessmanager.utils.Formatters;
import com.businessmanager.utils.MoneyUtils;
import com.businessmanager.utils.QuantityUtils;
import com.github.mikephil.charting.charts.BarChart;
import com.github.mikephil.charting.charts.PieChart;
import com.github.mikephil.charting.components.Legend;
import com.github.mikephil.charting.components.XAxis;
import com.github.mikephil.charting.data.BarData;
import com.github.mikephil.charting.data.BarDataSet;
import com.github.mikephil.charting.data.BarEntry;
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.progressindicator.LinearProgressIndicator;

import java.io.File;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Reports tab: Profit &amp; Loss (accrual), cash flow, monthly chart, expense categories,
 * payment modes, customers, transport &amp; labour and item-wise purchases, for the Indian
 * financial year, calendar year, a month or all time. Exports to PDF and CSV.
 */
public class ReportsFragment extends Fragment {

    private ReportsViewModel vm;
    private PdfFlow pdfFlow;
    private Application app;

    private TextView tvPeriod, tvEmpty;
    private LinearProgressIndicator progress;
    private LinearLayout llProfitLoss, llCashFlow, llModes, llCustomers, llOther, llItems;
    private BarChart chart;
    private PieChart pie;
    private MaterialButton btnPdf, btnCsv;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        pdfFlow = new PdfFlow(this);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_reports, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View v, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(v, savedInstanceState);
        app = requireActivity().getApplication();
        vm = new ViewModelProvider(this).get(ReportsViewModel.class);
        tvPeriod = v.findViewById(R.id.tv_period);
        tvEmpty = v.findViewById(R.id.tv_empty);
        progress = v.findViewById(R.id.progress);
        llProfitLoss = v.findViewById(R.id.ll_profit_loss);
        llCashFlow = v.findViewById(R.id.ll_cash_flow);
        llModes = v.findViewById(R.id.ll_payment_modes);
        llCustomers = v.findViewById(R.id.ll_customers);
        llOther = v.findViewById(R.id.ll_transport_labour);
        llItems = v.findViewById(R.id.ll_item_purchases);
        chart = v.findViewById(R.id.chart_monthly);
        pie = v.findViewById(R.id.pie_categories);
        btnPdf = v.findViewById(R.id.btn_export_pdf);
        btnCsv = v.findViewById(R.id.btn_export_csv);
        ((TextView) v.findViewById(R.id.tv_assumptions)).setText(ReportExport.ASSUMPTIONS);

        LocalDate today = LocalDate.now();
        String[] labels = new String[ReportPeriods.COUNT];
        for (int i = 0; i < labels.length; i++) labels[i] = ReportPeriods.label(i, today);
        ChipGroup chips = v.findViewById(R.id.chips_period);
        ChipHelper.setup(chips, labels, vm.getPeriod(), vm::setPeriod);

        setupBarChart();
        Charts.stylePie(pie, requireContext());
        btnPdf.setOnClickListener(x -> exportPdf());
        btnCsv.setOnClickListener(x -> exportCsv());

        vm.isLoading().observe(getViewLifecycleOwner(), b -> progress.setVisibility(Boolean.TRUE.equals(b) ? View.VISIBLE : View.GONE));
        vm.getReport().observe(getViewLifecycleOwner(), this::render);
    }

    @Override
    public void onResume() {
        super.onResume();
        vm.reload(); // numbers change whenever invoices, payments or expenses are edited
    }

    // ------------------------------------------------------------------ rendering

    private void render(ReportData d) {
        if (d == null) return;
        tvPeriod.setText(getString(R.string.date_range_format, Formatters.date(d.fromDay), Formatters.date(d.toDay)));
        tvEmpty.setVisibility(d.isEmpty() ? View.VISIBLE : View.GONE);

        llProfitLoss.removeAllViews();
        line(llProfitLoss, getString(R.string.report_revenue), null, MoneyUtils.format(d.revenuePaise), 0);
        if (d.taxPaise > 0) line(llProfitLoss, "   " + getString(R.string.report_gst_included), null, MoneyUtils.format(d.taxPaise), R.color.bm_text_secondary);
        line(llProfitLoss, getString(R.string.report_less_expenses), null, "- " + MoneyUtils.format(d.expensesPaise), 0);
        line(llProfitLoss, getString(R.string.report_less_purchase_expense), null, "- " + MoneyUtils.format(d.purchaseExpensePaise), 0);
        line(llProfitLoss, getString(R.string.report_less_purchase_job), null, "- " + MoneyUtils.format(d.purchaseJobPaise), 0);
        long net = d.netProfitPaise();
        line(llProfitLoss, getString(net >= 0 ? R.string.report_net_profit : R.string.report_net_loss),
                d.revenuePaise > 0 ? getString(R.string.report_margin, QuantityUtils.formatPercentBp(d.marginBp())) : null,
                MoneyUtils.format(Math.abs(net)), net >= 0 ? R.color.bm_positive : R.color.bm_negative);

        llCashFlow.removeAllViews();
        line(llCashFlow, getString(R.string.report_received), null, MoneyUtils.format(d.receivedPaise), 0);
        line(llCashFlow, getString(R.string.report_paid_expenses), null, "- " + MoneyUtils.format(d.expensesPaise), 0);
        line(llCashFlow, getString(R.string.report_paid_purchases), null, "- " + MoneyUtils.format(d.purchasesPaidPaise), 0);
        long cash = d.netCashPaise();
        line(llCashFlow, getString(cash >= 0 ? R.string.report_net_cash_in : R.string.report_net_cash_out), null,
                MoneyUtils.format(Math.abs(cash)), cash >= 0 ? R.color.bm_positive : R.color.bm_negative);

        renderBars(d.months);
        Charts.fillPie(pie, d.expenseCategories, MoneyUtils.format(d.expensesPaise));

        categories(llModes, d.paymentModes, true);
        llCustomers.removeAllViews();
        if (d.customers.isEmpty()) none(llCustomers);
        for (CustomerReportRow r : d.customers) {
            line(llCustomers, r.name, getString(R.string.report_customer_line, MoneyUtils.format(r.invoicedPaise),
                    MoneyUtils.format(r.receivedPaise)),
                    r.outstandingPaise > 0 ? getString(R.string.report_customer_due, MoneyUtils.format(r.outstandingPaise)) : "",
                    r.outstandingPaise > 0 ? R.color.bm_warning : 0);
        }

        llOther.removeAllViews();
        line(llOther, getString(R.string.report_assets), getString(R.string.report_assets_sub), MoneyUtils.format(d.purchaseAssetPaise), 0);
        line(llOther, getString(R.string.report_receivable), null, MoneyUtils.format(d.receivableNowPaise), R.color.bm_warning);
        line(llOther, getString(R.string.report_payable), null, MoneyUtils.format(d.payableNowPaise), 0);
        line(llOther, getString(R.string.report_transport_charged), null, MoneyUtils.format(d.transportChargedPaise), 0);
        line(llOther, getString(R.string.report_transport_cost), null, MoneyUtils.format(d.transportCostPaise), 0);
        line(llOther, getString(R.string.report_labour_charged), null, MoneyUtils.format(d.labourChargedPaise), 0);
        line(llOther, getString(R.string.report_labour_cost), null, MoneyUtils.format(d.labourCostPaise), 0);

        categories(llItems, d.itemPurchases, false);
    }

    private void categories(LinearLayout ll, List<CategoryTotal> rows, boolean enumNames) {
        ll.removeAllViews();
        if (rows.isEmpty()) {
            none(ll);
            return;
        }
        long total = 0;
        for (CategoryTotal t : rows) total += t.totalPaise;
        for (CategoryTotal t : rows) {
            line(ll, enumNames ? Formatters.enumLabel(t.category) : t.category, ReportExport.share(t.totalPaise, total),
                    MoneyUtils.format(t.totalPaise), 0);
        }
    }

    private void none(LinearLayout ll) {
        TextView tv = new TextView(requireContext());
        tv.setText(R.string.report_none);
        tv.setTextColor(ContextCompat.getColor(requireContext(), R.color.bm_text_secondary));
        ll.addView(tv);
    }

    private void line(LinearLayout parent, String label, @Nullable String sub, String value, @ColorRes int valueColor) {
        View row = LayoutInflater.from(requireContext()).inflate(R.layout.item_report_line, parent, false);
        ((TextView) row.findViewById(R.id.tv_label)).setText(label);
        TextView tvSub = row.findViewById(R.id.tv_sub);
        if (sub != null && !sub.isEmpty()) {
            tvSub.setText(sub);
            tvSub.setVisibility(View.VISIBLE);
        }
        TextView tvValue = row.findViewById(R.id.tv_value);
        tvValue.setText(value);
        if (valueColor != 0) tvValue.setTextColor(ContextCompat.getColor(requireContext(), valueColor));
        parent.addView(row);
    }

    private void setupBarChart() {
        int textColor = ContextCompat.getColor(requireContext(), R.color.bm_text_secondary);
        chart.getDescription().setEnabled(false);
        chart.setNoDataText(getString(R.string.chart_no_data));
        chart.setNoDataTextColor(textColor);
        chart.setPinchZoom(false);
        chart.setDoubleTapToZoomEnabled(false);
        chart.setScaleEnabled(false);
        chart.getAxisRight().setEnabled(false);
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

    /** Grouped bars per month: revenue, costs, received. Values are display-only (rupees as float). */
    private void renderBars(List<ReportData.Month> months) {
        boolean any = false;
        for (ReportData.Month m : months) any |= m.revenuePaise != 0 || m.costsPaise != 0 || m.receivedPaise != 0;
        if (!any) {
            chart.clear();
            return;
        }
        List<BarEntry> rev = new ArrayList<>(), cost = new ArrayList<>(), rec = new ArrayList<>();
        List<String> labels = new ArrayList<>();
        for (int i = 0; i < months.size(); i++) {
            ReportData.Month m = months.get(i);
            rev.add(new BarEntry(i, m.revenuePaise / 100f));
            cost.add(new BarEntry(i, m.costsPaise / 100f));
            rec.add(new BarEntry(i, m.receivedPaise / 100f));
            labels.add(m.label);
        }
        BarDataSet a = set(rev, R.string.report_chart_revenue, R.color.bm_chart_income);
        BarDataSet b = set(cost, R.string.report_chart_costs, R.color.bm_chart_expense);
        BarDataSet c = set(rec, R.string.report_chart_received, R.color.bm_chart_received);
        // groupSpace + (barSpace + barWidth) * 3 = 1.0
        float groupSpace = 0.19f, barSpace = 0.02f, barWidth = 0.25f;
        BarData data = new BarData(a, b, c);
        data.setBarWidth(barWidth);
        chart.setData(data);
        chart.getXAxis().setValueFormatter(new IndexAxisValueFormatter(labels));
        chart.getXAxis().setAxisMinimum(0f);
        chart.getXAxis().setAxisMaximum(months.size());
        chart.groupBars(0f, groupSpace, barSpace);
        chart.invalidate();
    }

    private BarDataSet set(List<BarEntry> entries, int label, @ColorRes int color) {
        BarDataSet s = new BarDataSet(entries, getString(label));
        s.setColor(ContextCompat.getColor(requireContext(), color));
        s.setDrawValues(false);
        return s;
    }

    // ------------------------------------------------------------------ export

    private void exportPdf() {
        ReportData d = vm.getReport().getValue();
        if (d == null) return;
        btnPdf.setEnabled(false);
        AppExecutors.run(() -> {
            BusinessProfile p = AppDatabase.getInstance(app).businessProfileDao().getNow();
            boolean logo = PdfFiles.logoFile(app).exists();
            return PdfService.document(app, ReportExport.toDocument(d, p, logo, Formatters.date(LocalDate.now().toEpochDay())),
                    ReportExport.fileStem(d));
        }, (RepoResult<File> res) -> {
            if (!isAdded()) return;
            btnPdf.setEnabled(true);
            if (!res.isOk()) {
                Toast.makeText(requireContext(), res.message, Toast.LENGTH_LONG).show();
                return;
            }
            String subject = getString(R.string.report_share_subject, d.periodLabel);
            pdfFlow.handle(PdfFlow.Purpose.PREVIEW, res.data, subject, subject, null);
        });
    }

    private void exportCsv() {
        ReportData d = vm.getReport().getValue();
        if (d == null) return;
        btnCsv.setEnabled(false);
        AppExecutors.run(() -> {
            try {
                return FileShare.writeText(app, ReportExport.fileStem(d) + ".csv", ReportExport.toCsv(d));
            } catch (java.io.IOException e) {
                return null;
            }
        }, (File f) -> {
            if (!isAdded()) return;
            btnCsv.setEnabled(true);
            if (f == null) {
                Toast.makeText(requireContext(), R.string.error_generic, Toast.LENGTH_LONG).show();
                return;
            }
            FileShare.share(requireContext(), f, "text/csv", getString(R.string.report_share_subject, d.periodLabel));
        });
    }
}
