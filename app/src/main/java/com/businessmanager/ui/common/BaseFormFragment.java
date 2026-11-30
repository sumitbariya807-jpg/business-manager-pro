package com.businessmanager.ui.common;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.appcompat.app.ActionBar;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;
import androidx.navigation.fragment.NavHostFragment;

import com.businessmanager.R;
import com.businessmanager.utils.MoneyUtils;
import com.businessmanager.utils.QuantityUtils;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

/**
 * Base for simple forms: tracks unsaved changes, asks "Discard changes?" on Back,
 * and offers safe parsing helpers that show errors under the field.
 */
public abstract class BaseFormFragment extends Fragment {

    private OnBackPressedCallback backCallback;
    private boolean dirty;
    /** True while the form is filled by code (or restored by Android) — not a user edit. */
    protected boolean filling;

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        dirty = savedInstanceState != null && savedInstanceState.getBoolean("form_dirty", false);
        backCallback = new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (dirty) confirmDiscard();
                else leave();
            }
        };
        requireActivity().getOnBackPressedDispatcher().addCallback(getViewLifecycleOwner(), backCallback);
    }

    @Override
    public void onViewStateRestored(@Nullable Bundle savedInstanceState) {
        filling = true;
        super.onViewStateRestored(savedInstanceState);
        filling = false;
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putBoolean("form_dirty", dirty);
    }

    protected void setTitle(@StringRes int title) {
        ActionBar bar = ((AppCompatActivity) requireActivity()).getSupportActionBar();
        if (bar != null) bar.setTitle(title);
    }

    /** Marks the form as edited whenever any of these fields change. Clears their errors too. */
    protected void watch(TextView... fields) {
        for (TextView f : fields) {
            f.addTextChangedListener(new TextWatcher() {
                @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
                @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
                @Override public void afterTextChanged(Editable s) {
                    if (!filling) dirty = true;
                }
            });
        }
    }

    protected void markDirty() {
        if (!filling) dirty = true;
    }

    protected boolean isDirty() {
        return dirty;
    }

    protected void confirmDiscard() {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.discard_changes_title)
                .setMessage(R.string.discard_changes_generic)
                .setNegativeButton(R.string.keep_editing, null)
                .setPositiveButton(R.string.discard, (d, w) -> leave())
                .show();
    }

    /** Leaves the screen without asking (after a successful save or a confirmed discard). */
    protected void leave() {
        dirty = false;
        if (backCallback != null) backCallback.setEnabled(false);
        NavHostFragment.findNavController(this).navigateUp();
    }

    // ---------------------------------------------------------------- parsing helpers

    protected static String text(TextView tv) {
        return tv.getText() == null ? "" : tv.getText().toString().trim();
    }

    protected static String textOrNull(TextView tv) {
        String s = text(tv);
        return s.isEmpty() ? null : s;
    }

    /** Amount in paise, or null (with an error under the field) if invalid / missing. */
    @Nullable
    protected Long amount(TextInputLayout til, TextInputEditText et, boolean required, boolean allowZero) {
        String s = text(et);
        til.setError(null);
        if (s.isEmpty()) {
            if (required) {
                til.setError(getString(R.string.error_required));
                return null;
            }
            return 0L;
        }
        try {
            long v = MoneyUtils.parseToPaise(s);
            if (v < 0 || (!allowZero && v == 0)) throw new NumberFormatException();
            return v;
        } catch (NumberFormatException | ArithmeticException e) {
            til.setError(getString(R.string.error_amount));
            return null;
        }
    }

    /** Quantity in thousandths, or null (with an error) if invalid. */
    @Nullable
    protected Long quantity(TextInputLayout til, TextInputEditText et) {
        til.setError(null);
        try {
            long v = QuantityUtils.parseMilli(text(et));
            if (v <= 0) throw new NumberFormatException();
            return v;
        } catch (NumberFormatException | ArithmeticException e) {
            til.setError(getString(R.string.error_quantity));
            return null;
        }
    }

    @Nullable
    protected String required(TextInputLayout til, TextView et) {
        String s = text(et);
        til.setError(s.isEmpty() ? getString(R.string.error_required) : null);
        return s.isEmpty() ? null : s;
    }

    /** "1500.00" style text for editing an amount (no grouping, no trailing .00). */
    protected static String plain(long paise) {
        return MoneyUtils.formatPlain(paise).replace(",", "").replace(".00", "");
    }
}
