package com.businessmanager.ui.purchase;

import android.app.Application;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.view.MenuProvider;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.ViewModelProvider;

import com.businessmanager.R;
import com.businessmanager.data.database.AppDatabase;
import com.businessmanager.data.entity.AccountingType;
import com.businessmanager.data.entity.InventoryItem;
import com.businessmanager.data.entity.Purchase;
import com.businessmanager.data.entity.PurchaseCategory;
import com.businessmanager.data.entity.Supplier;
import com.businessmanager.data.repository.InventoryRepository;
import com.businessmanager.data.repository.PurchaseRepository;
import com.businessmanager.data.repository.RepoResult;
import com.businessmanager.ui.common.AttachmentField;
import com.businessmanager.ui.common.BaseFormFragment;
import com.businessmanager.ui.common.ChipHelper;
import com.businessmanager.ui.common.DatePickers;
import com.businessmanager.ui.common.Dropdowns;
import com.businessmanager.utils.Formatters;
import com.businessmanager.utils.MoneyUtils;
import com.businessmanager.utils.QuantityUtils;
import com.businessmanager.viewmodel.RecordViewModel;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Add or edit a purchase. The user decides how it counts in Profit &amp; Loss:
 * Asset (kept and reused, optionally added to inventory), Expense, or Job material.
 */
public class PurchaseEditFragment extends BaseFormFragment {

    public static final String ARG_PURCHASE_ID = "purchaseId";

    private static final String S_DATE = "date", S_TYPE = "type", S_CATEGORY = "category",
            S_SUPPLIER = "supplier", S_INVENTORY = "inventory";
    /** Inventory choice: none, create a new item from this purchase, or an existing item id. */
    private static final long INV_NONE = 0, INV_NEW = -1;
    private static final AccountingType[] TYPES = AccountingType.values();
    private static final PurchaseCategory[] CATEGORIES = PurchaseCategory.values();
    private static final List<String> UNITS = Arrays.asList("pcs", "set", "pair", "box", "metre", "kg", "litre", "roll", "nos");

    private static final class FormData {
        Purchase purchase;
        List<Supplier> suppliers = new ArrayList<>();
        List<InventoryItem> items = new ArrayList<>();
    }

    private RecordViewModel vm;
    private PurchaseRepository repo;
    private Application app;
    private AttachmentField attachment;
    private long purchaseId;
    private FormData data;

    private TextInputLayout tilItem, tilCategory, tilQuantity, tilRate, tilPaid, tilInventory;
    private TextInputEditText etItem, etQuantity, etRate, etDate, etVendor, etPaid, etNotes;
    private MaterialAutoCompleteTextView acCategory, acUnit, acSupplier, acInventory;
    private TextView tvTotal, tvTypeHelp;
    private ChipGroup chipsType;
    private MaterialButton btnSave;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        attachment = new AttachmentField(this);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_purchase_edit, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        purchaseId = getArguments() != null ? getArguments().getLong(ARG_PURCHASE_ID, 0L) : 0L;
        setTitle(purchaseId > 0 ? R.string.title_edit_purchase : R.string.title_add_purchase);
        app = requireActivity().getApplication();
        repo = new PurchaseRepository(app);
        vm = new ViewModelProvider(this).get(RecordViewModel.class);

        tilItem = view.findViewById(R.id.til_item);
        tilCategory = view.findViewById(R.id.til_category);
        tilQuantity = view.findViewById(R.id.til_quantity);
        tilRate = view.findViewById(R.id.til_rate);
        tilPaid = view.findViewById(R.id.til_paid);
        tilInventory = view.findViewById(R.id.til_inventory);
        etItem = view.findViewById(R.id.et_item);
        etQuantity = view.findViewById(R.id.et_quantity);
        etRate = view.findViewById(R.id.et_rate);
        etDate = view.findViewById(R.id.et_date);
        etVendor = view.findViewById(R.id.et_vendor);
        etPaid = view.findViewById(R.id.et_paid);
        etNotes = view.findViewById(R.id.et_notes);
        acCategory = view.findViewById(R.id.ac_category);
        acUnit = view.findViewById(R.id.ac_unit);
        acSupplier = view.findViewById(R.id.ac_supplier);
        acInventory = view.findViewById(R.id.ac_inventory);
        tvTotal = view.findViewById(R.id.tv_total_preview);
        tvTypeHelp = view.findViewById(R.id.tv_type_help);
        chipsType = view.findViewById(R.id.chips_type);
        btnSave = view.findViewById(R.id.btn_save);
        watch(etItem, etQuantity, etRate, etVendor, etPaid, etNotes, acUnit);
        attachment.bind(view, vm, "purchase", this::markDirty);

        vm.state.putIfAbsent(S_DATE, LocalDate.now().toEpochDay());
        vm.state.putIfAbsent(S_TYPE, AccountingType.EXPENSE.ordinal());
        vm.state.putIfAbsent(S_INVENTORY, INV_NONE);
        Dropdowns.bind(acUnit, UNITS, u -> u, u -> markDirty());
        if (text(acUnit).isEmpty()) acUnit.setText("pcs", false);
        bindStatic();

        android.text.TextWatcher totals = new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(android.text.Editable s) { updateTotal(); }
        };
        etQuantity.addTextChangedListener(totals);
        etRate.addTextChangedListener(totals);
        etPaid.addTextChangedListener(totals);
        view.findViewById(R.id.btn_paid_full).setOnClickListener(v -> {
            long t = previewTotal();
            if (t >= 0) etPaid.setText(plain(t));
        });
        btnSave.setOnClickListener(v -> save());

        vm.load(() -> {
            AppDatabase db = AppDatabase.getInstance(app);
            FormData d = new FormData();
            d.suppliers.addAll(db.supplierDao().getAll());
            d.items.addAll(db.inventoryDao().getAllItems());
            if (purchaseId > 0) d.purchase = db.purchaseDao().getById(purchaseId);
            return d;
        });
        vm.<FormData>getRecord().observe(getViewLifecycleOwner(), this::onLoaded);
        vm.isBusy().observe(getViewLifecycleOwner(), b -> btnSave.setEnabled(!Boolean.TRUE.equals(b)));
        vm.getResults().observe(getViewLifecycleOwner(), e -> {
            RecordViewModel.Result r = e.getIfNotHandled();
            if (r != null) onResult(r);
        });
        if (purchaseId > 0) {
            requireActivity().addMenuProvider(new MenuProvider() {
                @Override
                public void onCreateMenu(@NonNull Menu menu, @NonNull MenuInflater inflater) {
                    inflater.inflate(R.menu.menu_purchase_edit, menu);
                }

                @Override
                public boolean onMenuItemSelected(@NonNull MenuItem item) {
                    if (item.getItemId() == R.id.action_supplier_payment) {
                        supplierPaymentDialog();
                        return true;
                    }
                    if (item.getItemId() == R.id.action_delete_purchase) {
                        new MaterialAlertDialogBuilder(requireContext())
                                .setTitle(R.string.delete_purchase_title)
                                .setMessage(R.string.delete_record_body)
                                .setNegativeButton(android.R.string.cancel, null)
                                .setPositiveButton(R.string.action_delete, (d, w) -> vm.run("delete", () -> repo.deleteSync(purchaseId)))
                                .show();
                        return true;
                    }
                    return false;
                }
            }, getViewLifecycleOwner(), Lifecycle.State.RESUMED);
        }
    }

    private void bindStatic() {
        Dropdowns.bind(acCategory, Arrays.asList(CATEGORIES), c -> Formatters.enumLabel(c.name()), c -> {
            vm.state.put(S_CATEGORY, c.ordinal());
            tilCategory.setError(null);
            markDirty();
        });
        Object cat = vm.state.get(S_CATEGORY);
        if (cat != null) Dropdowns.show(acCategory, CATEGORIES[(Integer) cat], c -> Formatters.enumLabel(c.name()));
        ChipHelper.setup(chipsType, new String[]{getString(R.string.accounting_asset),
                getString(R.string.accounting_expense), getString(R.string.accounting_job)}, (Integer) vm.state.get(S_TYPE), i -> {
            vm.state.put(S_TYPE, i);
            updateType();
            markDirty();
        });
        etDate.setText(Formatters.date((Long) vm.state.get(S_DATE)));
        etDate.setOnClickListener(v -> DatePickers.pick(this, (Long) vm.state.get(S_DATE), R.string.field_purchase_date, d -> {
            vm.state.put(S_DATE, d);
            etDate.setText(Formatters.date(d));
            markDirty();
        }));
        updateType();
    }

    private AccountingType type() {
        return TYPES[(Integer) vm.state.get(S_TYPE)];
    }

    /** Help text for the chosen accounting type; inventory only applies to assets. */
    private void updateType() {
        AccountingType t = type();
        tvTypeHelp.setText(t == AccountingType.ASSET ? R.string.accounting_help_asset
                : t == AccountingType.JOB_MATERIAL ? R.string.accounting_help_job : R.string.accounting_help_expense);
        tilInventory.setVisibility(t == AccountingType.ASSET ? View.VISIBLE : View.GONE);
    }

    private void onLoaded(FormData d) {
        data = d;
        if (purchaseId > 0 && d.purchase == null) {
            Toast.makeText(requireContext(), R.string.error_generic, Toast.LENGTH_SHORT).show();
            leave();
            return;
        }
        if (!vm.isFilled() && d.purchase != null) {
            Purchase p = d.purchase;
            filling = true;
            etItem.setText(p.itemName);
            etQuantity.setText(QuantityUtils.formatMilli(p.quantityMilli));
            acUnit.setText(p.unit, false);
            etRate.setText(plain(p.ratePaise));
            etVendor.setText(p.vendorName);
            etPaid.setText(plain(p.amountPaidPaise));
            etNotes.setText(p.notes);
            vm.state.put(S_DATE, p.purchaseDate);
            vm.state.put(S_TYPE, p.accountingType.ordinal());
            vm.state.put(S_CATEGORY, p.category.ordinal());
            vm.state.put(S_INVENTORY, p.inventoryItemId == null ? INV_NONE : p.inventoryItemId);
            if (p.supplierId != null) vm.state.put(S_SUPPLIER, p.supplierId);
            attachment.setInitial(p.attachmentUri);
            bindStatic();
            filling = false;
        } else if (!vm.isFilled()) {
            attachment.setInitial(null);
        }
        vm.markFilled();

        List<Supplier> suppliers = new ArrayList<>();
        suppliers.add(null);
        suppliers.addAll(d.suppliers);
        Dropdowns.bind(acSupplier, suppliers, this::supplierLabel, s -> {
            if (s == null) vm.state.remove(S_SUPPLIER); else vm.state.put(S_SUPPLIER, s.id);
            if (s != null && text(etVendor).isEmpty()) etVendor.setText(s.name);
            markDirty();
        });
        Dropdowns.show(acSupplier, selectedSupplier(), this::supplierLabel);

        List<Long> invOptions = new ArrayList<>();
        invOptions.add(INV_NONE);
        if (purchaseId == 0) invOptions.add(INV_NEW); // a new item can only be created with a new purchase
        for (InventoryItem i : d.items) invOptions.add(i.id);
        Dropdowns.bind(acInventory, invOptions, this::inventoryLabel, id -> {
            vm.state.put(S_INVENTORY, id);
            markDirty();
        });
        Dropdowns.show(acInventory, (Long) vm.state.get(S_INVENTORY), this::inventoryLabel);
        updateTotal();
    }

    private String inventoryLabel(Long id) {
        if (id == null || id == INV_NONE) return getString(R.string.inventory_none);
        if (id == INV_NEW) return getString(R.string.inventory_create_new);
        if (data != null) for (InventoryItem i : data.items) if (i.id == id) return i.name + " (" + i.unit + ")";
        return "#" + id;
    }

    private String supplierLabel(Supplier s) {
        return s == null ? getString(R.string.no_supplier) : s.name;
    }

    @Nullable
    private Supplier selectedSupplier() {
        Object id = vm.state.get(S_SUPPLIER);
        if (id == null || data == null) return null;
        for (Supplier s : data.suppliers) if (s.id == (Long) id) return s;
        return null;
    }

    /** Live total from quantity × rate; -1 while the inputs are incomplete. */
    private long previewTotal() {
        try {
            long q = QuantityUtils.parseMilli(text(etQuantity));
            long r = MoneyUtils.parseToPaise(text(etRate));
            if (q <= 0 || r < 0) return -1;
            return MoneyUtils.multiplyQuantity(q, r);
        } catch (RuntimeException e) {
            return -1;
        }
    }

    private void updateTotal() {
        long t = previewTotal();
        if (t < 0) {
            tvTotal.setVisibility(View.GONE);
            return;
        }
        long paid = 0;
        try {
            if (!text(etPaid).isEmpty()) paid = MoneyUtils.parseToPaise(text(etPaid));
        } catch (RuntimeException ignored) {
        }
        tvTotal.setVisibility(View.VISIBLE);
        tvTotal.setText(getString(R.string.purchase_total_preview, MoneyUtils.format(t), MoneyUtils.format(Math.max(0, t - paid))));
    }

    private void save() {
        String item = required(tilItem, etItem);
        Object cat = vm.state.get(S_CATEGORY);
        if (cat == null) tilCategory.setError(getString(R.string.error_required));
        Long qty = quantity(tilQuantity, etQuantity);
        Long rate = amount(tilRate, etRate, true, true);
        Long paid = text(etPaid).isEmpty() ? Long.valueOf(0) : amount(tilPaid, etPaid, false, true);
        if (item == null || cat == null || qty == null || rate == null || paid == null) return;
        long total = MoneyUtils.multiplyQuantity(qty, rate);
        if (paid > total) {
            tilPaid.setError(getString(R.string.error_paid_more_than_total));
            return;
        }
        tilPaid.setError(null);
        Purchase p = new Purchase();
        p.id = purchaseId;
        p.itemName = item;
        p.category = CATEGORIES[(Integer) cat];
        p.quantityMilli = qty;
        p.unit = text(acUnit).isEmpty() ? "pcs" : text(acUnit);
        p.ratePaise = rate;
        p.amountPaidPaise = paid;
        p.purchaseDate = (Long) vm.state.get(S_DATE);
        p.accountingType = type();
        p.vendorName = textOrNull(etVendor);
        p.notes = textOrNull(etNotes);
        Supplier s = selectedSupplier();
        p.supplierId = s == null ? null : s.id;
        p.attachmentUri = attachment.getPath();
        long inv = (Long) vm.state.get(S_INVENTORY);
        boolean createItem = p.accountingType == AccountingType.ASSET && inv == INV_NEW;
        p.inventoryItemId = p.accountingType == AccountingType.ASSET && inv > 0 ? inv : null;
        vm.run("save", () -> {
            if (createItem) {
                // Create the inventory item with zero stock; the purchase then adds its quantity.
                InventoryItem it = new InventoryItem();
                it.name = p.itemName;
                it.category = p.category;
                it.unit = p.unit;
                it.purchasePricePaise = p.ratePaise;
                RepoResult<Long> created = new InventoryRepository(app).saveItemSync(it);
                if (!created.isOk()) return created;
                p.inventoryItemId = created.data;
            }
            return repo.saveSync(p);
        });
    }

    private void supplierPaymentDialog() {
        if (data == null || data.purchase == null) return;
        View v = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_amount, null, false);
        TextInputLayout til = v.findViewById(R.id.til_amount);
        TextInputEditText et = v.findViewById(R.id.et_amount);
        til.setHint(getString(R.string.supplier_payment_hint));
        long payable = data.purchase.payablePaise();
        et.setText(plain(payable));
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.supplier_payment_title)
                .setMessage(getString(R.string.supplier_totals, MoneyUtils.format(data.purchase.totalPaise), MoneyUtils.format(payable)))
                .setView(v)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.save, (d, w) -> {
                    Long amt = amount(til, et, true, false);
                    if (amt != null) vm.run("supplier_payment", () -> repo.recordSupplierPaymentSync(purchaseId, amt));
                })
                .show();
    }

    private void onResult(RecordViewModel.Result r) {
        RepoResult<?> res = r.result;
        if (!res.isOk()) {
            new MaterialAlertDialogBuilder(requireContext())
                    .setMessage(res.message == null ? getString(R.string.error_generic) : res.message)
                    .setPositiveButton(android.R.string.ok, null).show();
            return;
        }
        switch (r.tag) {
            case "supplier_payment":
                Toast.makeText(requireContext(), R.string.supplier_payment_saved, Toast.LENGTH_SHORT).show();
                leave();
                return;
            case "delete":
                com.businessmanager.utils.Attachments.delete(attachment.getPath());
                Toast.makeText(requireContext(), R.string.purchase_deleted, Toast.LENGTH_SHORT).show();
                leave();
                return;
            default:
                attachment.commitSaved();
                Toast.makeText(requireContext(), R.string.purchase_saved, Toast.LENGTH_SHORT).show();
                leave();
        }
    }
}
