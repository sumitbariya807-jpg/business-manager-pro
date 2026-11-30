package com.businessmanager.ui.customer;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.ActionBar;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.NavOptions;
import androidx.navigation.fragment.NavHostFragment;

import com.businessmanager.R;
import com.businessmanager.data.entity.Customer;
import com.businessmanager.data.repository.RepoResult;
import com.businessmanager.utils.CustomerValidator;
import com.businessmanager.viewmodel.CustomerEditViewModel;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

/** Add (customerId = 0) or edit a customer. Asks before discarding unsaved changes. */
public class CustomerEditFragment extends Fragment {

    /** Nav argument: true = return the new customer's id to the previous screen instead of opening it. */
    public static final String ARG_RETURN_RESULT = "returnResult";
    /** Key in the previous screen's SavedStateHandle holding the new customer's id. */
    public static final String RESULT_NEW_CUSTOMER_ID = "new_customer_id";

    private CustomerEditViewModel viewModel;
    private TextInputLayout tilName, tilPhone, tilEmail;
    private TextInputEditText etName, etPhone, etCompany, etEmail, etAddress, etNotes;
    private MaterialButton btnSave;
    private Customer original;
    private boolean dirty = false;
    private boolean filling = false;
    private OnBackPressedCallback backCallback;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_customer_edit, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        long id = getArguments() != null ? getArguments().getLong(CustomerListFragment.ARG_CUSTOMER_ID, 0L) : 0L;
        viewModel = new ViewModelProvider(this).get(CustomerEditViewModel.class);
        viewModel.start(id);

        ActionBar bar = ((AppCompatActivity) requireActivity()).getSupportActionBar();
        if (bar != null) bar.setTitle(id > 0 ? R.string.title_edit_customer : R.string.title_add_customer);

        tilName = view.findViewById(R.id.til_name);
        tilPhone = view.findViewById(R.id.til_phone);
        tilEmail = view.findViewById(R.id.til_email);
        etName = view.findViewById(R.id.et_name);
        etPhone = view.findViewById(R.id.et_phone);
        etCompany = view.findViewById(R.id.et_company);
        etEmail = view.findViewById(R.id.et_email);
        etAddress = view.findViewById(R.id.et_address);
        etNotes = view.findViewById(R.id.et_notes);
        btnSave = view.findViewById(R.id.btn_save);

        // After rotation the fields keep their text automatically; treat the form as edited.
        dirty = savedInstanceState != null && savedInstanceState.getBoolean("dirty", false);

        TextWatcher watcher = new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable s) {
                if (!filling) {
                    dirty = true;
                    backCallback.setEnabled(true);
                }
                tilName.setError(null);
                tilPhone.setError(null);
                tilEmail.setError(null);
            }
        };
        for (TextInputEditText et : new TextInputEditText[]{etName, etPhone, etCompany, etEmail, etAddress, etNotes}) {
            et.addTextChangedListener(watcher);
        }

        backCallback = new OnBackPressedCallback(dirty) {
            @Override
            public void handleOnBackPressed() {
                confirmDiscard();
            }
        };
        requireActivity().getOnBackPressedDispatcher().addCallback(getViewLifecycleOwner(), backCallback);

        btnSave.setOnClickListener(v -> attemptSave());

        viewModel.getLoaded().observe(getViewLifecycleOwner(), c -> {
            if (c == null) {
                Toast.makeText(requireContext(), R.string.customer_not_found, Toast.LENGTH_SHORT).show();
                NavHostFragment.findNavController(this).navigateUp();
                return;
            }
            original = c;
            if (!viewModel.isFormFilled()) {
                fill(c);
                viewModel.markFormFilled();
            }
        });
        viewModel.isSaving().observe(getViewLifecycleOwner(), saving -> {
            btnSave.setEnabled(!Boolean.TRUE.equals(saving));
            btnSave.setText(Boolean.TRUE.equals(saving) ? R.string.saving : R.string.save);
        });
        viewModel.getSaveResult().observe(getViewLifecycleOwner(), event -> {
            RepoResult<Long> r = event.getIfNotHandled();
            if (r != null) onSaved(r);
        });
    }

    /** Android restores typed text here; that is not a user edit. */
    @Override
    public void onViewStateRestored(@Nullable Bundle savedInstanceState) {
        filling = true;
        super.onViewStateRestored(savedInstanceState);
        filling = false;
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putBoolean("dirty", dirty);
    }

    private void fill(Customer c) {
        filling = true;
        etName.setText(c.name);
        etPhone.setText(c.phone);
        etCompany.setText(c.companyName);
        etEmail.setText(c.email);
        etAddress.setText(c.address);
        etNotes.setText(c.notes);
        filling = false;
    }

    private void attemptSave() {
        String name = text(etName);
        String phone = text(etPhone);
        String email = text(etEmail);
        String nameErr = CustomerValidator.validateName(name);
        String phoneErr = CustomerValidator.validatePhone(phone);
        String emailErr = CustomerValidator.validateEmail(email);
        tilName.setError(nameErr);
        tilPhone.setError(phoneErr);
        tilEmail.setError(emailErr);
        if (nameErr != null) { etName.requestFocus(); return; }
        if (phoneErr != null) { etPhone.requestFocus(); return; }
        if (emailErr != null) { etEmail.requestFocus(); return; }

        Customer c = new Customer();
        if (original != null) {
            c.id = original.id;
            c.isArchived = original.isArchived;
            c.createdAt = original.createdAt;
        }
        c.name = name;
        c.phone = phone;
        c.companyName = text(etCompany);
        c.email = email;
        c.address = text(etAddress);
        c.notes = text(etNotes);
        viewModel.save(c);
    }

    private void onSaved(RepoResult<Long> r) {
        if (r.isOk() && r.data != null) {
            dirty = false;
            backCallback.setEnabled(false);
            Toast.makeText(requireContext(), R.string.customer_saved, Toast.LENGTH_SHORT).show();
            boolean returnResult = getArguments() != null && getArguments().getBoolean(ARG_RETURN_RESULT, false);
            if (viewModel.isNew() && returnResult) {
                androidx.navigation.NavController nc = NavHostFragment.findNavController(this);
                androidx.navigation.NavBackStackEntry prev = nc.getPreviousBackStackEntry();
                if (prev != null) prev.getSavedStateHandle().set(RESULT_NEW_CUSTOMER_ID, r.data);
                nc.navigateUp();
            } else if (viewModel.isNew()) {
                // Go straight to the new customer's profile; Back then returns to where we came from.
                Bundle args = new Bundle();
                args.putLong(CustomerListFragment.ARG_CUSTOMER_ID, r.data);
                NavOptions options = new NavOptions.Builder()
                        .setPopUpTo(R.id.customerEditFragment, true).build();
                NavHostFragment.findNavController(this).navigate(R.id.customerDetailFragment, args, options);
            } else {
                NavHostFragment.findNavController(this).navigateUp();
            }
            return;
        }
        String msg = r.message != null ? r.message : getString(R.string.error_could_not_save);
        if (msg.toLowerCase(java.util.Locale.ENGLISH).contains("phone")) {
            tilPhone.setError(msg);
            etPhone.requestFocus();
        } else if (msg.toLowerCase(java.util.Locale.ENGLISH).contains("name")) {
            tilName.setError(msg);
        } else if (msg.toLowerCase(java.util.Locale.ENGLISH).contains("email")) {
            tilEmail.setError(msg);
        } else {
            Snackbar.make(requireView(), msg, Snackbar.LENGTH_LONG).show();
        }
    }

    private void confirmDiscard() {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.discard_changes_title)
                .setMessage(R.string.discard_changes_body)
                .setNegativeButton(R.string.keep_editing, null)
                .setPositiveButton(R.string.discard, (d, w) -> {
                    backCallback.setEnabled(false);
                    NavHostFragment.findNavController(this).navigateUp();
                })
                .show();
    }

    private static String text(TextInputEditText et) {
        return et.getText() == null ? "" : et.getText().toString().trim();
    }
}
