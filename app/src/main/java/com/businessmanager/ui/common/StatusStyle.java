package com.businessmanager.ui.common;

import android.content.res.ColorStateList;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import com.businessmanager.R;
import com.businessmanager.data.model.HistoryItem;

/** Colours the small status pill (Paid = green, Overdue = red ...). */
public final class StatusStyle {

    private StatusStyle() {
    }

    public static void apply(TextView pill, String text, HistoryItem.Tone tone) {
        int bg, fg;
        switch (tone) {
            case POSITIVE: bg = R.color.bm_pill_green; fg = R.color.bm_positive; break;
            case WARNING: bg = R.color.bm_pill_amber; fg = R.color.bm_warning; break;
            case NEGATIVE: bg = R.color.bm_pill_red; fg = R.color.bm_negative; break;
            case INFO: bg = R.color.bm_pill_blue; fg = R.color.bm_navy; break;
            case NEUTRAL:
            default: bg = R.color.bm_pill_grey; fg = R.color.bm_text_secondary; break;
        }
        pill.setText(text);
        pill.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(pill.getContext(), bg)));
        pill.setTextColor(ContextCompat.getColor(pill.getContext(), fg));
    }
}
