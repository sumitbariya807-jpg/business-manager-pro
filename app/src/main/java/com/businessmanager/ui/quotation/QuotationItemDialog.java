package com.businessmanager.ui.quotation;

import android.app.Dialog;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.DialogFragment;

import com.businessmanager.R;
import com.businessmanager.data.entity.QuotationItem;
import com.businessmanager.utils.MoneyUtils;
import com.businessmanager.utils.QuantityUtils;
import com.google.android.material.checkbox.MaterialCheckBox;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

/**
 * Add or edit one item. Shows "Amount = qty × rate (× days for pcs)" live. The result is returned to the
 * editor with the Fragment Result API, so it survives screen rotation.
 */
public class QuotationItemDialog extends DialogFragment {

    public static final String REQUEST_KEY = "quotation_item";
    public static final String TAG = "QuotationItemDialog";
    private static final String K_INDEX = "index", K_NAME = "name", K_DESC = "desc", K_QTY = "qty",
            K_UNIT = "unit", K_RATE = "rate", K_OPTIONAL = "optional", K_SELECTED = "selected", K_DAYS = "days";

    static final String[] UNITS = {"pcs", "sq. ft.", "ft.", "kg", "hours", "days", "series", "lot", "set",
            "nos", "metre", "litre"};

    /** Units charged per rental day: the Days field is shown for these. */
    static boolean usesDays(String unit) {
        return "pcs".equalsIgnoreCase(unit == null ? "" : unit.trim());
    }

    /** @param index -1 to add a new item */
    public static QuotationItemDialog newInstance(int index, @Nullable QuotationItem item, boolean optional) {
        Bundle b = new Bundle();
        b.putInt(K_INDEX, index);
        if (item != null) {
            b.putString(K_NAME, item.itemName);
            b.putString(K_DESC, item.description);
            b.putLong(K_QTY, item.quantityMilli);
            b.putString(K_UNIT, item.unit);
            b.putLong(K_RATE, item.ratePaise);
            b.putInt(K_DAYS, item.days);
            b.putBoolean(K_OPTIONAL, item.isOptional);
            b.putBoolean(K_SELECTED, item.isSelected);
        } else {
            b.putBoolean(K_OPTIONAL, optional);
        }
        QuotationItemDialog d = new QuotationItemDialog();
        d.setArguments(b);
        return d;
    }

    /** Reads the result bundle sent to the editor. */
    public static int resultIndex(Bundle b) {
        return b.getInt(K_INDEX, -1);
    }

    public static QuotationItem resultItem(Bundle b) {
        QuotationItem it = new QuotationItem();
        it.itemName = b.getString(K_NAME, "");
        it.description = b.getString(K_DESC);
        it.quantityMilli = b.getLong(K_QTY);
        it.unit = b.getString(K_UNIT, "pcs");
        it.ratePaise = b.getLong(K_RATE);
        it.days = Math.max(1, b.getInt(K_DAYS, 1));
        it.isOptional = b.getBoolean(K_OPTIONAL);
        it.isSelected = b.getBoolean(K_SELECTED);
        return it;
    }

    private TextInputLayout tilName, tilQty, tilRate, tilDays;
    private TextInputEditText etName, etDesc, etQty, etRate, etDays;
    private MaterialAutoCompleteTextView acUnit;
    private MaterialSwitch swOptional;
    private MaterialCheckBox cbSelected;
    private TextView tvAmount;

    @NonNull
    @Override
    public Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        Bundle args = requireArguments();
        View v = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_quotation_item, null, false);
        tilName = v.findViewById(R.id.til_item_name);
        tilQty = v.findViewById(R.id.til_quantity);
        tilRate = v.findViewById(R.id.til_rate);
        etName = v.findViewById(R.id.et_item_name);
        etDesc = v.findViewById(R.id.et_item_description);
        etQty = v.findViewById(R.id.et_quantity);
        etRate = v.findViewById(R.id.et_rate);
        acUnit = v.findViewById(R.id.ac_unit);
        swOptional = v.findViewById(R.id.switch_optional);
        cbSelected = v.findViewById(R.id.cb_selected);
        tvAmount = v.findViewById(R.id.tv_amount_preview);
        tilDays = v.findViewById(R.id.til_days);
        etDays = v.findViewById(R.id.et_days);
        acUnit.setSimpleItems(UNITS);

        if (savedInstanceState == null) {
            etName.setText(args.getString(K_NAME, ""));
            etDesc.setText(args.getString(K_DESC));
            if (args.containsKey(K_QTY)) etQty.setText(QuantityUtils.formatMilli(args.getLong(K_QTY)));
            acUnit.setText(args.getString(K_UNIT, "pcs"), false);
            etDays.setText(String.valueOf(Math.max(1, args.getInt(K_DAYS, 1))));
            if (args.containsKey(K_RATE)) etRate.setText(MoneyUtils.formatPlain(args.getLong(K_RATE)).replace(",", ""));
            swOptional.setChecked(args.getBoolean(K_OPTIONAL));
            cbSelected.setChecked(args.getBoolean(K_SELECTED));
        }
        cbSelected.setVisibility(swOptional.isChecked() ? View.VISIBLE : View.GONE);
        swOptional.setOnCheckedChangeListener((b, checked) -> {
            cbSelected.setVisibility(checked ? View.VISIBLE : View.GONE);
            if (!checked) cbSelected.setChecked(false);
        });

        TextWatcher preview = new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable s) {
                updatePreview();
            }
        };
        etQty.addTextChangedListener(preview);
        etRate.addTextChangedListener(preview);
        etDays.addTextChangedListener(preview);
        acUnit.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable s) {
                updateDaysVisibility();
                updatePreview();
            }
        });
        updateDaysVisibility();
        updatePreview();

        boolean editing = args.getInt(K_INDEX, -1) >= 0;
        AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(args.getBoolean(K_OPTIONAL) ? R.string.title_optional_upgrade : R.string.title_item)
                .setView(v)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(editing ? R.string.save : R.string.add_item, null)
                .create();
        // Validate before closing: the default button would close even with errors.
        dialog.setOnShowListener(d -> {
            Button ok = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            ok.setOnClickListener(x -> {
                if (submit()) dismiss();
            });
        });
        return dialog;
    }

    private void updateDaysVisibility() {
        tilDays.setVisibility(usesDays(text(acUnit)) ? View.VISIBLE : View.GONE);
    }

    /** Days entered (1 when the field is hidden or empty); -1 when invalid. */
    private int days() {
        if (!usesDays(text(acUnit))) return 1;
        String d = text(etDays);
        if (d.isEmpty()) return 1;
        try {
            int n = Integer.parseInt(d);
            return n >= 1 && n <= 3650 ? n : -1;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private void updatePreview() {
        try {
            long qty = QuantityUtils.parseMilli(text(etQty));
            long rate = MoneyUtils.parseToPaise(text(etRate));
            int days = Math.max(1, days());
            long perDay = MoneyUtils.multiplyQuantity(qty, rate);
            tvAmount.setText(days > 1
                    ? getString(R.string.item_amount_preview_days,
                    MoneyUtils.format(com.businessmanager.utils.BillCalculator.amount(qty, rate, days)),
                    MoneyUtils.format(perDay), days)
                    : getString(R.string.item_amount_preview, MoneyUtils.format(perDay)));
        } catch (NumberFormatException | ArithmeticException e) {
            tvAmount.setText(getString(R.string.item_amount_preview, "—"));
        }
    }

    private boolean submit() {
        boolean ok = true;
        String name = text(etName);
        tilName.setError(name.isEmpty() ? getString(R.string.error_required) : null);
        if (name.isEmpty()) ok = false;
        long qty = 0, rate = 0;
        try {
            qty = QuantityUtils.parseMilli(text(etQty));
            if (qty <= 0) throw new NumberFormatException();
            tilQty.setError(null);
        } catch (NumberFormatException | ArithmeticException e) {
            tilQty.setError(getString(R.string.error_quantity));
            ok = false;
        }
        try {
            rate = MoneyUtils.parseToPaise(text(etRate));
            if (rate < 0) throw new NumberFormatException();
            tilRate.setError(null);
        } catch (NumberFormatException | ArithmeticException e) {
            tilRate.setError(getString(R.string.error_amount));
            ok = false;
        }
        int days = days();
        if (days < 0) {
            tilDays.setError(getString(R.string.error_days));
            ok = false;
        } else {
            tilDays.setError(null);
        }
        if (!ok) return false;
        try {
            com.businessmanager.utils.BillCalculator.amount(qty, rate, days); // overflow guard
        } catch (ArithmeticException e) {
            tilRate.setError(getString(R.string.error_amount));
            return false;
        }
        String unit = text(acUnit);
        Bundle r = new Bundle();
        r.putInt(K_INDEX, requireArguments().getInt(K_INDEX, -1));
        r.putString(K_NAME, name);
        String desc = text(etDesc);
        r.putString(K_DESC, desc.isEmpty() ? null : desc);
        r.putLong(K_QTY, qty);
        r.putString(K_UNIT, unit.isEmpty() ? "pcs" : unit);
        r.putLong(K_RATE, rate);
        r.putInt(K_DAYS, days);
        r.putBoolean(K_OPTIONAL, swOptional.isChecked());
        r.putBoolean(K_SELECTED, swOptional.isChecked() && cbSelected.isChecked());
        getParentFragmentManager().setFragmentResult(REQUEST_KEY, r);
        return true;
    }

    private static String text(TextView tv) {
        return tv.getText() == null ? "" : tv.getText().toString().trim();
    }
}
