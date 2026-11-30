package com.businessmanager.ui.common;

import androidx.annotation.StringRes;
import androidx.fragment.app.Fragment;

import com.google.android.material.datepicker.MaterialDatePicker;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

/** Material date picker that works in "epoch days", the format dates are stored in. */
public final class DatePickers {

    public interface OnPicked {
        void onPicked(long epochDay);
    }

    private DatePickers() {
    }

    public static void pick(Fragment f, long epochDay, @StringRes int title, OnPicked onPicked) {
        long selection = LocalDate.ofEpochDay(epochDay).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli();
        MaterialDatePicker<Long> picker = MaterialDatePicker.Builder.datePicker()
                .setTitleText(title)
                .setSelection(selection)
                .build();
        picker.addOnPositiveButtonClickListener(sel -> {
            if (sel != null) {
                onPicked.onPicked(Instant.ofEpochMilli(sel).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay());
            }
        });
        picker.show(f.getChildFragmentManager(), "date_picker");
    }
}
