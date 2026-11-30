package com.businessmanager.ui.purchase;

import android.app.Application;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Toast;

import androidx.lifecycle.LiveData;

import com.businessmanager.R;
import com.businessmanager.adapters.SimpleRowAdapter;
import com.businessmanager.data.entity.InventoryItem;
import com.businessmanager.data.entity.InventoryTxnType;
import com.businessmanager.data.model.HistoryItem;
import com.businessmanager.data.repository.InventoryRepository;
import com.businessmanager.data.repository.RepoResult;
import com.businessmanager.ui.common.BaseListFragment;
import com.businessmanager.ui.common.Dropdowns;
import com.businessmanager.utils.AppExecutors;
import com.businessmanager.utils.MoneyUtils;
import com.businessmanager.utils.QuantityUtils;
import com.businessmanager.viewmodel.ListViewModel;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.Callable;

/**
 * Optional inventory: how many chairs, lights, coolers ... are available, rented out,
 * damaged or borrowed. Every change is a recorded stock movement.
 */
public class InventoryFragment extends BaseListFragment<InventoryItem> {

    private static final List<String> UNITS = Arrays.asList("pcs", "set", "pair", "box", "metre", "kg", "roll", "nos");

    /** Actions in the item menu, in display order. Null type = edit / delete. */
    private static final InventoryTxnType[] ACTION_TYPES = {InventoryTxnType.RENT_OUT, InventoryTxnType.RETURN_FROM_RENT,
            InventoryTxnType.MARK_DAMAGED, InventoryTxnType.REPAIRED, InventoryTxnType.BORROW_IN,
            InventoryTxnType.RETURN_BORROWED, InventoryTxnType.ADJUSTMENT, InventoryTxnType.ADJUSTMENT, null, null};
    private static final int[] ACTION_LABELS = {R.string.inv_rent_out, R.string.inv_return, R.string.inv_damaged,
            R.string.inv_repaired, R.string.inv_borrow, R.string.inv_return_borrowed, R.string.inv_add_stock,
            R.string.inv_remove_stock, R.string.inv_edit, R.string.inv_delete};

    private InventoryRepository repo;

    static LiveData<? extends List<?>> source(Application app, ListViewModel.Filters f) {
        return new InventoryRepository(app).observeItems(f.query);
    }

    @Override
    protected SimpleRowAdapter<InventoryItem> createAdapter() {
        return new SimpleRowAdapter<>(
                i -> "i" + i.id,
                i -> i.name + i.unit + i.totalQtyMilli + i.availableQtyMilli + i.rentedQtyMilli + i.damagedQtyMilli
                        + i.borrowedQtyMilli + i.rentalRatePaise + i.purchasePricePaise,
                (i, row) -> {
                    row.title(i.name)
                            .line2(getString(R.string.inventory_line, q(i.availableQtyMilli), q(i.totalQtyMilli), i.unit))
                            .line3(getString(R.string.inventory_line2, q(i.rentedQtyMilli), q(i.damagedQtyMilli), q(i.borrowedQtyMilli))
                                    + (i.rentalRatePaise > 0 || i.purchasePricePaise > 0 ? "\n" + getString(R.string.inventory_rates,
                                    MoneyUtils.format(i.rentalRatePaise), MoneyUtils.format(i.purchasePricePaise)) : ""))
                            .amount(q(i.availableQtyMilli))
                            .amountLabel(i.unit);
                    if (i.damagedQtyMilli > 0) row.status(getString(R.string.status_damaged), HistoryItem.Tone.WARNING);
                    else if (i.availableQtyMilli == 0 && i.totalQtyMilli > 0) row.status(getString(R.string.status_all_out), HistoryItem.Tone.INFO);
                    else row.status(null, HistoryItem.Tone.NEUTRAL);
                },
                this::actions);
    }

    private static String q(long milli) {
        return QuantityUtils.formatMilliGrouped(milli);
    }

    @Override
    protected void configure(View view) {
        repo = new InventoryRepository(requireActivity().getApplication());
        vm.init(InventoryFragment::source, null, 0, 0, true, true, true);
        search(R.string.hint_search_inventory);
        newButton(R.string.add_inventory_item, () -> itemDialog(null));
    }

    @Override
    protected void onList(List<InventoryItem> list) {
        showList(list, list.isEmpty() ? "" : list.size() + " items", R.drawable.ic_expense,
                R.string.empty_inventory_title, R.string.empty_inventory_body);
    }

    private void actions(InventoryItem item) {
        String[] labels = new String[ACTION_LABELS.length];
        for (int i = 0; i < labels.length; i++) labels[i] = getString(ACTION_LABELS[i]);
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(item.name)
                .setItems(labels, (d, which) -> {
                    if (which == 8) itemDialog(item);
                    else if (which == 9) confirmDelete(item);
                    else quantityDialog(item, ACTION_TYPES[which], labels[which], which == 7);
                })
                .show();
    }

    private void quantityDialog(InventoryItem item, InventoryTxnType type, String title, boolean negative) {
        View v = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_quantity, null, false);
        TextInputLayout til = v.findViewById(R.id.til_qty);
        TextInputEditText etQty = v.findViewById(R.id.et_qty);
        TextInputEditText etNotes = v.findViewById(R.id.et_notes);
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(title + " · " + item.name)
                .setView(v)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.save, (d, w) -> {
                    long qty;
                    try {
                        qty = QuantityUtils.parseMilli(String.valueOf(etQty.getText()));
                    } catch (RuntimeException e) {
                        qty = 0;
                    }
                    if (qty <= 0) {
                        Toast.makeText(requireContext(), R.string.error_quantity, Toast.LENGTH_SHORT).show();
                        return;
                    }
                    long signed = negative ? -qty : qty;
                    String notes = etNotes.getText() == null ? null : etNotes.getText().toString();
                    run(() -> repo.moveStockSync(item.id, type, signed, LocalDate.now().toEpochDay(), notes),
                            R.string.stock_updated);
                })
                .show();
        til.setHint(getString(R.string.field_quantity_plain) + " (" + item.unit + ")");
    }

    private void itemDialog(InventoryItem existing) {
        View v = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_inventory_item, null, false);
        TextInputEditText etName = v.findViewById(R.id.et_name);
        MaterialAutoCompleteTextView acUnit = v.findViewById(R.id.ac_unit);
        TextInputEditText etOpening = v.findViewById(R.id.et_opening);
        TextInputEditText etBuy = v.findViewById(R.id.et_purchase_price);
        TextInputEditText etRent = v.findViewById(R.id.et_rental_rate);
        TextInputEditText etNotes = v.findViewById(R.id.et_notes);
        Dropdowns.bind(acUnit, UNITS, u -> u, u -> { });
        if (existing != null) {
            etName.setText(existing.name);
            acUnit.setText(existing.unit, false);
            v.findViewById(R.id.til_opening).setVisibility(View.GONE); // quantities change only via movements
            if (existing.purchasePricePaise > 0) etBuy.setText(MoneyUtils.formatPlain(existing.purchasePricePaise));
            if (existing.rentalRatePaise > 0) etRent.setText(MoneyUtils.formatPlain(existing.rentalRatePaise));
            etNotes.setText(existing.notes);
        } else {
            acUnit.setText("pcs", false);
        }
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(existing == null ? R.string.add_inventory_item : R.string.inv_edit)
                .setView(v)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.save, (d, w) -> {
                    InventoryItem it = new InventoryItem();
                    if (existing != null) {
                        it.id = existing.id;
                        it.category = existing.category;
                        it.totalQtyMilli = existing.totalQtyMilli;
                        it.availableQtyMilli = existing.availableQtyMilli;
                        it.borrowedQtyMilli = existing.borrowedQtyMilli;
                        it.rentedQtyMilli = existing.rentedQtyMilli;
                        it.damagedQtyMilli = existing.damagedQtyMilli;
                        it.createdAt = existing.createdAt;
                    }
                    try {
                        it.name = String.valueOf(etName.getText());
                        it.unit = String.valueOf(acUnit.getText());
                        if (existing == null) it.totalQtyMilli = parseQty(etOpening);
                        it.purchasePricePaise = parseMoney(etBuy);
                        it.rentalRatePaise = parseMoney(etRent);
                        it.notes = etNotes.getText() == null ? null : etNotes.getText().toString();
                    } catch (RuntimeException e) {
                        Toast.makeText(requireContext(), R.string.error_invalid_number, Toast.LENGTH_LONG).show();
                        return;
                    }
                    run(() -> repo.saveItemSync(it), R.string.item_saved);
                })
                .show();
    }

    private static long parseQty(TextInputEditText et) {
        String s = et.getText() == null ? "" : et.getText().toString().trim();
        return s.isEmpty() ? 0 : QuantityUtils.parseMilli(s);
    }

    private static long parseMoney(TextInputEditText et) {
        String s = et.getText() == null ? "" : et.getText().toString().trim();
        return s.isEmpty() ? 0 : MoneyUtils.parseToPaise(s);
    }

    private void confirmDelete(InventoryItem item) {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.delete_item_title)
                .setMessage(R.string.delete_item_body)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.action_delete, (d, w) -> run(() -> repo.deleteItemSync(item.id), R.string.item_deleted))
                .show();
    }

    private void run(Callable<? extends RepoResult<?>> work, int successMessage) {
        AppExecutors.run(work, res -> {
            if (!isAdded()) return;
            if (res.isOk()) {
                Toast.makeText(requireContext(), successMessage, Toast.LENGTH_SHORT).show();
            } else {
                new MaterialAlertDialogBuilder(requireContext()).setMessage(res.message)
                        .setPositiveButton(android.R.string.ok, null).show();
            }
        });
    }
}
