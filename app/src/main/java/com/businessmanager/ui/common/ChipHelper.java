package com.businessmanager.ui.common;

import android.view.LayoutInflater;
import android.view.View;

import com.businessmanager.R;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;

/** Creates a row of single-choice filter chips in code. */
public final class ChipHelper {

    public interface OnSelect {
        void onSelect(int index);
    }

    private ChipHelper() {
    }

    public static void setup(ChipGroup group, String[] labels, int selected, OnSelect listener) {
        group.removeAllViews();
        int[] ids = new int[labels.length];
        LayoutInflater inflater = LayoutInflater.from(group.getContext());
        for (int i = 0; i < labels.length; i++) {
            Chip chip = (Chip) inflater.inflate(R.layout.item_filter_chip, group, false);
            ids[i] = View.generateViewId();
            chip.setId(ids[i]);
            chip.setText(labels[i]);
            group.addView(chip);
        }
        if (selected >= 0 && selected < ids.length) group.check(ids[selected]);
        group.setOnCheckedStateChangeListener((g, checked) -> {
            if (checked.isEmpty()) return;
            int id = checked.get(0);
            for (int i = 0; i < ids.length; i++) {
                if (ids[i] == id) {
                    listener.onSelect(i);
                    return;
                }
            }
        });
    }
}
