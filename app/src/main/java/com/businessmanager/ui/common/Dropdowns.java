package com.businessmanager.ui.common;

import com.google.android.material.textfield.MaterialAutoCompleteTextView;

import java.util.ArrayList;
import java.util.List;

/** Binds a list of objects to an exposed dropdown field. */
public final class Dropdowns {

    public interface Label<T> {
        String label(T item);
    }

    public interface OnPick<T> {
        void onPick(T item);
    }

    private Dropdowns() {
    }

    /** Fills the dropdown; returns the list actually shown (so callers can find positions). */
    public static <T> List<T> bind(MaterialAutoCompleteTextView view, List<T> items, Label<T> label, OnPick<T> onPick) {
        List<T> copy = new ArrayList<>(items);
        String[] labels = new String[copy.size()];
        for (int i = 0; i < labels.length; i++) labels[i] = label.label(copy.get(i));
        view.setSimpleItems(labels);
        view.setOnItemClickListener((parent, v, position, id) -> {
            if (position >= 0 && position < copy.size()) onPick.onPick(copy.get(position));
        });
        return copy;
    }

    /** Shows {@code item}'s label in the field without opening the list. */
    public static <T> void show(MaterialAutoCompleteTextView view, T item, Label<T> label) {
        view.setText(item == null ? "" : label.label(item), false);
    }

    /** Enum names -> readable labels ("BANK_TRANSFER" -> "Bank transfer"). */
    public static <E extends Enum<E>> String[] enumLabels(E[] values) {
        String[] out = new String[values.length];
        for (int i = 0; i < values.length; i++) out[i] = com.businessmanager.utils.Formatters.enumLabel(values[i].name());
        return out;
    }
}
