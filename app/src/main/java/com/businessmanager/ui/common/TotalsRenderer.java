package com.businessmanager.ui.common;

import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import com.businessmanager.R;
import com.businessmanager.data.entity.TransportType;
import com.businessmanager.utils.MoneyUtils;
import com.businessmanager.utils.QuantityUtils;
import com.businessmanager.utils.TransportCalc;

/** Fills a LinearLayout with "label ........ amount" rows for quotation / invoice totals. */
public final class TotalsRenderer {

    private TotalsRenderer() {
    }

    public static void render(LinearLayout container, long subtotal, long discount, int taxBp, long tax,
                              TransportType transportType, long transport, String additionalLabel,
                              long additional, long grand, long optionalNotIncluded) {
        container.removeAllViews();
        row(container, container.getContext().getString(R.string.total_subtotal), MoneyUtils.format(subtotal), false);
        if (discount > 0) {
            row(container, container.getContext().getString(R.string.total_discount), "- " + MoneyUtils.format(discount), false);
        }
        if (taxBp > 0) {
            row(container, "GST @ " + QuantityUtils.formatPercentBp(taxBp) + "%", MoneyUtils.format(tax), false);
        }
        if (transportType != TransportType.NONE && transport > 0) {
            row(container, TransportCalc.label(transportType), MoneyUtils.format(transport), false);
        }
        if (additional > 0) {
            row(container, additionalLabel != null && !additionalLabel.trim().isEmpty() ? additionalLabel
                    : container.getContext().getString(R.string.total_additional), MoneyUtils.format(additional), false);
        }
        row(container, container.getContext().getString(R.string.total_grand), MoneyUtils.format(grand), true);
        if (optionalNotIncluded > 0) {
            TextView note = new TextView(container.getContext());
            note.setText(container.getContext().getString(R.string.optional_not_included,
                    MoneyUtils.format(optionalNotIncluded)));
            note.setTextColor(ContextCompat.getColor(container.getContext(), R.color.bm_warning));
            note.setPadding(0, 8, 0, 0);
            container.addView(note);
        }
    }

    private static void row(LinearLayout container, String label, String value, boolean grand) {
        View v = LayoutInflater.from(container.getContext()).inflate(R.layout.layout_total_row, container, false);
        TextView l = v.findViewById(R.id.tv_label);
        TextView val = v.findViewById(R.id.tv_value);
        l.setText(label);
        val.setText(value);
        if (grand) {
            int c = ContextCompat.getColor(container.getContext(), R.color.bm_on_surface);
            l.setTextColor(c);
            l.setTypeface(l.getTypeface(), android.graphics.Typeface.BOLD);
            val.setTypeface(val.getTypeface(), android.graphics.Typeface.BOLD);
            val.setTextSize(18);
            v.setPadding(0, 10, 0, 0);
        }
        container.addView(v);
    }
}
