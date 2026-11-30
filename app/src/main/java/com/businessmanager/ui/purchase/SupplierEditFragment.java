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
import com.businessmanager.data.entity.Supplier;
import com.businessmanager.data.repository.RepoResult;
import com.businessmanager.data.repository.SupplierRepository;
import com.businessmanager.ui.common.BaseFormFragment;
import com.businessmanager.utils.MoneyUtils;
import com.businessmanager.viewmodel.RecordViewModel;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

/** Add or edit a supplier / vendor. */
public class SupplierEditFragment extends BaseFormFragment {

    public static final String ARG_SUPPLIER_ID = "supplierId";

    private static final class FormData {
        Supplier supplier;
        long purchased, payable;
    }

    private RecordViewModel vm;
    private SupplierRepository repo;
    private long supplierId;
    private TextInputLayout tilName;
    private TextInputEditText etName, etPhone, etEmail, etAddress, etGstin, etNotes;
    private TextView tvTotals;
    private MaterialButton btnSave;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_supplier_edit, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        supplierId = getArguments() != null ? getArguments().getLong(ARG_SUPPLIER_ID, 0L) : 0L;
        setTitle(supplierId > 0 ? R.string.title_edit_supplier : R.string.title_add_supplier);
        Application app = requireActivity().getApplication();
        repo = new SupplierRepository(app);
        vm = new ViewModelProvider(this).get(RecordViewModel.class);
        tilName = view.findViewById(R.id.til_name);
        etName = view.findViewById(R.id.et_name);
        etPhone = view.findViewById(R.id.et_phone);
        etEmail = view.findViewById(R.id.et_email);
        etAddress = view.findViewById(R.id.et_address);
        etGstin = view.findViewById(R.id.et_gstin);
        etNotes = view.findViewById(R.id.et_notes);
        tvTotals = view.findViewById(R.id.tv_supplier_totals);
        btnSave = view.findViewById(R.id.btn_save);
        watch(etName, etPhone, etEmail, etAddress, etGstin, etNotes);
        btnSave.setOnClickListener(v -> save());

        if (supplierId > 0) {
            vm.load(() -> {
                AppDatabase db = AppDatabase.getInstance(app);
                FormData d = new FormData();
                d.supplier = db.supplierDao().getById(supplierId);
                for (com.businessmanager.data.entity.Purchase p : db.purchaseDao().getForSupplier(supplierId)) {
                    d.purchased += p.totalPaise;
                    d.payable += p.payablePaise();
                }
                return d;
            });
            vm.<FormData>getRecord().observe(getViewLifecycleOwner(), this::onLoaded);
            requireActivity().addMenuProvider(new MenuProvider() {
                @Override
                public void onCreateMenu(@NonNull Menu menu, @NonNull MenuInflater inflater) {
                    inflater.inflate(R.menu.menu_supplier_edit, menu);
                }

                @Override
                public boolean onMenuItemSelected(@NonNull MenuItem item) {
                    if (item.getItemId() != R.id.action_delete_supplier) return false;
                    new MaterialAlertDialogBuilder(requireContext())
                            .setTitle(R.string.delete_supplier_title)
                            .setMessage(R.string.delete_supplier_body)
                            .setNegativeButton(android.R.string.cancel, null)
                            .setPositiveButton(R.string.action_delete, (d, w) -> vm.run("delete", () -> repo.deleteSync(supplierId)))
                            .show();
                    return true;
                }
            }, getViewLifecycleOwner(), Lifecycle.State.RESUMED);
        }
        vm.isBusy().observe(getViewLifecycleOwner(), b -> btnSave.setEnabled(!Boolean.TRUE.equals(b)));
        vm.getResults().observe(getViewLifecycleOwner(), e -> {
            RecordViewModel.Result r = e.getIfNotHandled();
            if (r != null) onResult(r);
        });
    }

    private void onLoaded(FormData d) {
        if (d.supplier == null) {
            Toast.makeText(requireContext(), R.string.error_generic, Toast.LENGTH_SHORT).show();
            leave();
            return;
        }
        tvTotals.setVisibility(View.VISIBLE);
        tvTotals.setText(getString(R.string.supplier_totals, MoneyUtils.format(d.purchased), MoneyUtils.format(d.payable)));
        if (vm.isFilled()) return;
        filling = true;
        Supplier s = d.supplier;
        etName.setText(s.name);
        etPhone.setText(s.phone);
        etEmail.setText(s.email);
        etAddress.setText(s.address);
        etGstin.setText(s.gstin);
        etNotes.setText(s.notes);
        filling = false;
        vm.markFilled();
    }

    private void save() {
        String name = required(tilName, etName);
        if (name == null) return;
        Supplier s = new Supplier();
        s.id = supplierId;
        s.name = name;
        s.phone = textOrNull(etPhone);
        s.email = textOrNull(etEmail);
        s.address = textOrNull(etAddress);
        s.gstin = textOrNull(etGstin);
        s.notes = textOrNull(etNotes);
        vm.run("save", () -> repo.saveSync(s));
    }

    private void onResult(RecordViewModel.Result r) {
        RepoResult<?> res = r.result;
        if (!res.isOk()) {
            new MaterialAlertDialogBuilder(requireContext())
                    .setMessage(res.message == null ? getString(R.string.error_generic) : res.message)
                    .setPositiveButton(android.R.string.ok, null).show();
            return;
        }
        Toast.makeText(requireContext(), "delete".equals(r.tag) ? R.string.supplier_deleted : R.string.supplier_saved,
                Toast.LENGTH_SHORT).show();
        leave();
    }
}
