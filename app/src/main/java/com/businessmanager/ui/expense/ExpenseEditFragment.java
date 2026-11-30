package com.businessmanager.ui.expense;

import android.app.Application;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.view.MenuProvider;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.ViewModelProvider;

import com.businessmanager.R;
import com.businessmanager.data.database.AppDatabase;
import com.businessmanager.data.entity.Expense;
import com.businessmanager.data.entity.ExpenseCategory;
import com.businessmanager.data.entity.PaymentMode;
import com.businessmanager.data.entity.Supplier;
import com.businessmanager.data.repository.ExpenseRepository;
import com.businessmanager.data.repository.RepoResult;
import com.businessmanager.ui.common.AttachmentField;
import com.businessmanager.ui.common.BaseFormFragment;
import com.businessmanager.ui.common.ChipHelper;
import com.businessmanager.ui.common.DatePickers;
import com.businessmanager.ui.common.Dropdowns;
import com.businessmanager.utils.Formatters;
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

/** Add or edit a business expense, with an optional receipt photo. */
public class ExpenseEditFragment extends BaseFormFragment {

    public static final String ARG_EXPENSE_ID = "expenseId";

    private static final String S_DATE = "date", S_MODE = "mode", S_CATEGORY = "category", S_SUPPLIER = "supplier";
    private static final PaymentMode[] MODES = PaymentMode.values();
    private static final ExpenseCategory[] CATEGORIES = ExpenseCategory.values();

    private static final class FormData {
        Expense expense;
        List<Supplier> suppliers = new ArrayList<>();
    }

    private RecordViewModel vm;
    private ExpenseRepository repo;
    private AttachmentField attachment;
    private long expenseId;
    private FormData data;

    private TextInputLayout tilTitle, tilCategory, tilAmount;
    private TextInputEditText etTitle, etAmount, etDate, etVendor, etDescription;
    private MaterialAutoCompleteTextView acCategory, acSupplier;
    private ChipGroup chipsMode;
    private MaterialButton btnSave;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        attachment = new AttachmentField(this);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_expense_edit, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        expenseId = getArguments() != null ? getArguments().getLong(ARG_EXPENSE_ID, 0L) : 0L;
        setTitle(expenseId > 0 ? R.string.title_edit_expense : R.string.title_add_expense);
        Application app = requireActivity().getApplication();
        repo = new ExpenseRepository(app);
        vm = new ViewModelProvider(this).get(RecordViewModel.class);

        tilTitle = view.findViewById(R.id.til_title);
        tilCategory = view.findViewById(R.id.til_category);
        tilAmount = view.findViewById(R.id.til_amount);
        etTitle = view.findViewById(R.id.et_title);
        etAmount = view.findViewById(R.id.et_amount);
        etDate = view.findViewById(R.id.et_date);
        etVendor = view.findViewById(R.id.et_vendor);
        etDescription = view.findViewById(R.id.et_description);
        acCategory = view.findViewById(R.id.ac_category);
        acSupplier = view.findViewById(R.id.ac_supplier);
        chipsMode = view.findViewById(R.id.chips_mode);
        btnSave = view.findViewById(R.id.btn_save);
        watch(etTitle, etAmount, etVendor, etDescription);
        attachment.bind(view, vm, "expense", this::markDirty);

        vm.state.putIfAbsent(S_DATE, LocalDate.now().toEpochDay());
        vm.state.putIfAbsent(S_MODE, PaymentMode.CASH.ordinal());
        bindStatic();
        btnSave.setOnClickListener(v -> save());

        vm.load(() -> {
            AppDatabase db = AppDatabase.getInstance(app);
            FormData d = new FormData();
            d.suppliers.addAll(db.supplierDao().getAll());
            if (expenseId > 0) d.expense = db.expenseDao().getById(expenseId);
            return d;
        });
        vm.<FormData>getRecord().observe(getViewLifecycleOwner(), this::onLoaded);
        vm.isBusy().observe(getViewLifecycleOwner(), b -> btnSave.setEnabled(!Boolean.TRUE.equals(b)));
        vm.getResults().observe(getViewLifecycleOwner(), e -> {
            RecordViewModel.Result r = e.getIfNotHandled();
            if (r != null) onResult(r);
        });
        if (expenseId > 0) {
            requireActivity().addMenuProvider(new MenuProvider() {
                @Override
                public void onCreateMenu(@NonNull Menu menu, @NonNull MenuInflater inflater) {
                    inflater.inflate(R.menu.menu_expense_edit, menu);
                }

                @Override
                public boolean onMenuItemSelected(@NonNull MenuItem item) {
                    if (item.getItemId() != R.id.action_delete_expense) return false;
                    new MaterialAlertDialogBuilder(requireContext())
                            .setTitle(R.string.delete_expense_title)
                            .setMessage(R.string.delete_record_body)
                            .setNegativeButton(android.R.string.cancel, null)
                            .setPositiveButton(R.string.action_delete, (d, w) -> vm.run("delete", () -> repo.deleteSync(expenseId)))
                            .show();
                    return true;
                }
            }, getViewLifecycleOwner(), Lifecycle.State.RESUMED);
        }
    }

    /** Category dropdown, date and payment mode chips (their values live in vm.state). */
    private void bindStatic() {
        Dropdowns.bind(acCategory, Arrays.asList(CATEGORIES), c -> Formatters.enumLabel(c.name()), c -> {
            vm.state.put(S_CATEGORY, c.ordinal());
            tilCategory.setError(null);
            markDirty();
        });
        Object cat = vm.state.get(S_CATEGORY);
        if (cat != null) Dropdowns.show(acCategory, CATEGORIES[(Integer) cat], c -> Formatters.enumLabel(c.name()));
        ChipHelper.setup(chipsMode, Dropdowns.enumLabels(MODES), (Integer) vm.state.get(S_MODE), i -> {
            vm.state.put(S_MODE, i);
            markDirty();
        });
        etDate.setText(Formatters.date((Long) vm.state.get(S_DATE)));
        etDate.setOnClickListener(v -> DatePickers.pick(this, (Long) vm.state.get(S_DATE), R.string.field_expense_date, d -> {
            vm.state.put(S_DATE, d);
            etDate.setText(Formatters.date(d));
            markDirty();
        }));
    }

    private void onLoaded(FormData d) {
        data = d;
        if (expenseId > 0 && d.expense == null) {
            Toast.makeText(requireContext(), R.string.error_generic, Toast.LENGTH_SHORT).show();
            leave();
            return;
        }
        if (!vm.isFilled() && d.expense != null) {
            Expense e = d.expense;
            filling = true;
            etTitle.setText(e.title);
            etAmount.setText(plain(e.amountPaise));
            etVendor.setText(e.vendorName);
            etDescription.setText(e.description);
            vm.state.put(S_DATE, e.expenseDate);
            vm.state.put(S_MODE, e.paymentMode.ordinal());
            vm.state.put(S_CATEGORY, e.category.ordinal());
            if (e.supplierId != null) vm.state.put(S_SUPPLIER, e.supplierId);
            attachment.setInitial(e.receiptUri);
            bindStatic();
            filling = false;
        } else if (!vm.isFilled()) {
            attachment.setInitial(null);
        }
        vm.markFilled();
        List<Supplier> options = new ArrayList<>();
        options.add(null);
        options.addAll(d.suppliers);
        Dropdowns.bind(acSupplier, options, this::supplierLabel, s -> {
            if (s == null) vm.state.remove(S_SUPPLIER); else vm.state.put(S_SUPPLIER, s.id);
            if (s != null && text(etVendor).isEmpty()) etVendor.setText(s.name);
            markDirty();
        });
        Dropdowns.show(acSupplier, selectedSupplier(), this::supplierLabel);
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

    private void save() {
        String title = required(tilTitle, etTitle);
        Object cat = vm.state.get(S_CATEGORY);
        if (cat == null) tilCategory.setError(getString(R.string.error_required));
        Long amount = amount(tilAmount, etAmount, true, false);
        if (title == null || cat == null || amount == null) return;
        Expense e = new Expense();
        e.id = expenseId;
        e.title = title;
        e.category = CATEGORIES[(Integer) cat];
        e.amountPaise = amount;
        e.expenseDate = (Long) vm.state.get(S_DATE);
        e.paymentMode = MODES[(Integer) vm.state.get(S_MODE)];
        e.vendorName = textOrNull(etVendor);
        e.description = textOrNull(etDescription);
        Supplier s = selectedSupplier();
        e.supplierId = s == null ? null : s.id;
        e.receiptUri = attachment.getPath();
        vm.run("save", () -> repo.saveSync(e));
    }

    private void onResult(RecordViewModel.Result r) {
        RepoResult<?> res = r.result;
        if (!res.isOk()) {
            new MaterialAlertDialogBuilder(requireContext())
                    .setMessage(res.message == null ? getString(R.string.error_generic) : res.message)
                    .setPositiveButton(android.R.string.ok, null).show();
            return;
        }
        if ("delete".equals(r.tag)) {
            com.businessmanager.utils.Attachments.delete(attachment.getPath());
            Toast.makeText(requireContext(), R.string.expense_deleted, Toast.LENGTH_SHORT).show();
        } else {
            attachment.commitSaved();
            Toast.makeText(requireContext(), R.string.expense_saved, Toast.LENGTH_SHORT).show();
        }
        leave();
    }
}
