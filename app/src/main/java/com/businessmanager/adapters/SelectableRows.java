package com.businessmanager.adapters;

import android.view.View;

import com.google.android.material.card.MaterialCardView;

/** Shows a row (a MaterialCardView) as selected: check mark in the corner and a coloured border. */
final class SelectableRows {

    private SelectableRows() {
    }

    static void bind(View itemView, boolean selectionActive, boolean selected) {
        if (itemView instanceof MaterialCardView) {
            MaterialCardView card = (MaterialCardView) itemView;
            card.setCheckable(selectionActive);
            card.setChecked(selectionActive && selected);
        } else {
            itemView.setActivated(selected);
        }
    }
}
