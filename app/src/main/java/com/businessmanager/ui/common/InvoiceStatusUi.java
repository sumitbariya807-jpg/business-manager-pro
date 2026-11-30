package com.businessmanager.ui.common;

import android.content.Context;

import com.businessmanager.R;
import com.businessmanager.data.entity.InvoiceStatus;
import com.businessmanager.data.model.HistoryItem;
import com.businessmanager.utils.Formatters;
import com.businessmanager.utils.InvoiceStatusCalculator;

/** Label and colour for an invoice status pill ("Overdue 25d" in red, "Paid" in green ...). */
public final class InvoiceStatusUi {

    private InvoiceStatusUi() {
    }

    public static HistoryItem.Tone tone(InvoiceStatus s) {
        switch (s) {
            case PAID: return HistoryItem.Tone.POSITIVE;
            case PARTIALLY_PAID: return HistoryItem.Tone.WARNING;
            case OVERDUE: return HistoryItem.Tone.NEGATIVE;
            case UNPAID: return HistoryItem.Tone.INFO;
            default: return HistoryItem.Tone.NEUTRAL;
        }
    }

    public static String label(Context ctx, InvoiceStatus s, long dueDay, long today) {
        if (s == InvoiceStatus.OVERDUE) {
            return ctx.getString(R.string.overdue_days, (int) InvoiceStatusCalculator.overdueDays(dueDay, today));
        }
        return Formatters.enumLabel(s.name());
    }
}
