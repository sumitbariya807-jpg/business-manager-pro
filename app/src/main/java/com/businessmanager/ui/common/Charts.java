package com.businessmanager.ui.common;

import android.content.Context;

import androidx.core.content.ContextCompat;

import com.businessmanager.R;
import com.businessmanager.data.model.CategoryTotal;
import com.businessmanager.utils.Formatters;
import com.github.mikephil.charting.charts.PieChart;
import com.github.mikephil.charting.components.Legend;
import com.github.mikephil.charting.data.PieData;
import com.github.mikephil.charting.data.PieDataSet;
import com.github.mikephil.charting.data.PieEntry;
import com.github.mikephil.charting.formatter.PercentFormatter;

import java.util.ArrayList;
import java.util.List;

/** Shared chart styling (MPAndroidChart). Chart numbers are display-only; all maths stays in paise. */
public final class Charts {

    /** Distinct, colour-blind-friendly palette matching the app's navy/green theme. */
    public static final int[] PALETTE = {0xFF0B2545, 0xFF2E9E6B, 0xFFE08600, 0xFF4F7CAC, 0xFFC62828,
            0xFF7B5EA7, 0xFF1B998B, 0xFF8D6E63, 0xFF90A4AE, 0xFFD81B60, 0xFF5D9C59};

    private Charts() {
    }

    public static void stylePie(PieChart pie, Context ctx) {
        pie.getDescription().setEnabled(false);
        pie.setUsePercentValues(true);
        pie.setHoleRadius(55f);
        pie.setTransparentCircleRadius(60f);
        pie.setDrawEntryLabels(false);
        pie.setHoleColor(ContextCompat.getColor(ctx, R.color.bm_surface));
        pie.setCenterTextColor(ContextCompat.getColor(ctx, R.color.bm_on_surface));
        pie.setNoDataText(ctx.getString(R.string.chart_no_data));
        pie.setNoDataTextColor(ContextCompat.getColor(ctx, R.color.bm_text_secondary));
        Legend l = pie.getLegend();
        l.setTextColor(ContextCompat.getColor(ctx, R.color.bm_text_secondary));
        l.setWordWrapEnabled(true);
        l.setHorizontalAlignment(Legend.LegendHorizontalAlignment.CENTER);
        l.setVerticalAlignment(Legend.LegendVerticalAlignment.BOTTOM);
    }

    /** Fills a pie chart from category totals; the centre shows the overall total. */
    public static void fillPie(PieChart pie, List<CategoryTotal> totals, String centerText) {
        List<PieEntry> entries = new ArrayList<>();
        List<Integer> colors = new ArrayList<>();
        int i = 0;
        for (CategoryTotal t : totals) {
            if (t.totalPaise <= 0) continue;
            entries.add(new PieEntry(t.totalPaise / 100f, Formatters.enumLabel(t.category)));
            colors.add(PALETTE[i++ % PALETTE.length]);
        }
        if (entries.isEmpty()) {
            pie.clear();
            return;
        }
        PieDataSet set = new PieDataSet(entries, "");
        set.setColors(colors);
        set.setSliceSpace(2f);
        PieData data = new PieData(set);
        data.setValueFormatter(new PercentFormatter(pie));
        data.setValueTextSize(11f);
        data.setValueTextColor(0xFFFFFFFF);
        pie.setData(data);
        pie.setCenterText(centerText);
        pie.invalidate();
    }
}
