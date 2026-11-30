package com.businessmanager.ui.document;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.ActionBar;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.NavBackStackEntry;
import androidx.navigation.NavController;
import androidx.navigation.NavOptions;
import androidx.navigation.fragment.NavHostFragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.businessmanager.R;
import com.businessmanager.adapters.QuotationLineAdapter;
import com.businessmanager.ui.quotation.QuotationItemDialog;
import com.businessmanager.ui.quotation.QuotationListFragment;
import com.businessmanager.data.entity.Customer;
import com.businessmanager.data.entity.Quotation;
import com.businessmanager.data.entity.QuotationItem;
import com.businessmanager.data.entity.TransportType;
import com.businessmanager.data.repository.RepoResult;
import com.businessmanager.ui.common.TotalsRenderer;
import com.businessmanager.ui.customer.CustomerEditFragment;
import com.businessmanager.ui.customer.CustomerListFragment;
import com.businessmanager.utils.Formatters;
import com.businessmanager.utils.MoneyUtils;
import com.businessmanager.utils.QuantityUtils;
import com.businessmanager.viewmodel.DocumentEditorViewModel;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.datepicker.MaterialDatePicker;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

/**
 * Create or edit a quotation or an invoice (same screen, chosen by the "mode" argument): customer, dates, unlimited items (with optional upgrades),
 * discount, GST, transport (one way / both ways / custom), extra charges, notes, terms.
 * Totals update live as you type.
 */
public class DocumentEditFragment extends Fragment {

    /** Nav argument: "quotation" or "invoice". */
    public static final String ARG_MODE = "mode";
    public static final String ARG_INVOICE_ID = "invoiceId";
    public static final String MODE_INVOICE = "invoice";

    private DocumentEditorViewModel.Mode mode;
    private com.google.android.material.materialswitch.MaterialSwitch switchDraft;

    private DocumentEditorViewModel vm;
    private QuotationLineAdapter adapter;
    private final List<Customer> customerList = new ArrayList<>();

    private TextInputLayout tilCustomer, tilDiscount, tilTax, tilTransport, tilAdditional;
    private MaterialAutoCompleteTextView acCustomer;
    private TextInputEditText etDate, etValidUntil, etProject, etLocation, etDescription,
            etDiscount, etTax, etTransport, etAdditionalLabel, etAdditional, etNotes, etTerms;
    private ChipGroup chipsTransport;
    private TextView tvNoItems, tvTotalsError, tvBottomTotal;
    private LinearLayout totalsContainer;
    private MaterialButton btnSave;
    private OnBackPressedCallback backCallback;
    /** Suppresses "dirty" while the form is being filled programmatically. */
    private boolean filling;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_quotation_edit, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        Bundle args = getArguments() != null ? getArguments() : new Bundle();
        mode = MODE_INVOICE.equals(args.getString(ARG_MODE)) ? DocumentEditorViewModel.Mode.INVOICE
                : DocumentEditorViewModel.Mode.QUOTATION;
        boolean invoice = mode == DocumentEditorViewModel.Mode.INVOICE;
        long docId = invoice ? args.getLong(ARG_INVOICE_ID, 0L) : args.getLong(QuotationListFragment.ARG_QUOTATION_ID, 0L);
        long presetCustomer = args.getLong(CustomerListFragment.ARG_CUSTOMER_ID, 0L);
        vm = new ViewModelProvider(this).get(DocumentEditorViewModel.class);
        vm.start(mode, docId, presetCustomer);

        ActionBar bar = ((AppCompatActivity) requireActivity()).getSupportActionBar();
        if (bar != null) {
            bar.setTitle(invoice ? (docId > 0 ? R.string.title_edit_invoice : R.string.title_new_invoice)
                    : (docId > 0 ? R.string.title_edit_quotation : R.string.title_new_quotation));
        }

        bind(view);
        if (invoice) {
            ((TextInputLayout) view.findViewById(R.id.til_date)).setHint(R.string.field_invoice_date);
            ((TextInputLayout) view.findViewById(R.id.til_valid_until)).setHint(R.string.field_due_date);
            view.findViewById(R.id.btn_add_upgrade).setVisibility(View.GONE);
            view.findViewById(R.id.til_description).setVisibility(View.GONE);
        }
        switchDraft = view.findViewById(R.id.switch_draft);
        switchDraft.setOnCheckedChangeListener((b, checked) -> {
            if (!filling) vm.setDraftInvoice(checked);
        });
        if (docId > 0) setupDeleteMenu(invoice, docId);
        setupItems(view);
        setupCustomers(view);
        setupDates();
        setupCharges();

        backCallback = new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (vm.isDirty()) confirmDiscard();
                else leave();
            }
        };
        requireActivity().getOnBackPressedDispatcher().addCallback(getViewLifecycleOwner(), backCallback);
        btnSave.setOnClickListener(v -> save());

        vm.getLoaded().observe(getViewLifecycleOwner(), q -> {
            if (q == null) {
                Toast.makeText(requireContext(), mode == DocumentEditorViewModel.Mode.INVOICE
                        ? R.string.invoice_not_found : R.string.quotation_not_found, Toast.LENGTH_SHORT).show();
                leave();
                return;
            }
            if (!vm.isFormFilled()) {
                fill(q);
                vm.markFormFilled();
            }
            switchDraft.setVisibility(vm.canBeDraft() ? View.VISIBLE : View.GONE);
            filling = true;
            switchDraft.setChecked(vm.isDraftInvoice());
            filling = false;
            showCustomerName();
        });
        vm.getItems().observe(getViewLifecycleOwner(), list -> {
            adapter.setItems(list);
            tvNoItems.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
        });
        vm.getTotals().observe(getViewLifecycleOwner(), this::renderTotals);
        vm.isSaving().observe(getViewLifecycleOwner(), s -> {
            btnSave.setEnabled(!Boolean.TRUE.equals(s));
            btnSave.setText(Boolean.TRUE.equals(s) ? R.string.saving : R.string.save);
        });
        vm.getSaveResult().observe(getViewLifecycleOwner(), e -> {
            RepoResult<Long> r = e.getIfNotHandled();
            if (r != null) onSaved(r);
        });

        // Item dialog results
        getChildFragmentManager().setFragmentResultListener(QuotationItemDialog.REQUEST_KEY, getViewLifecycleOwner(),
                (key, bundle) -> {
                    int index = QuotationItemDialog.resultIndex(bundle);
                    QuotationItem item = QuotationItemDialog.resultItem(bundle);
                    if (index < 0) vm.addItem(item);
                    else vm.updateItem(index, item);
                });

        // A customer added from this screen comes back here and is selected automatically.
        NavBackStackEntry entry = NavHostFragment.findNavController(this).getCurrentBackStackEntry();
        if (entry != null) {
            entry.getSavedStateHandle().<Long>getLiveData(CustomerEditFragment.RESULT_NEW_CUSTOMER_ID)
                    .observe(getViewLifecycleOwner(), id -> {
                        if (id != null && id > 0) {
                            vm.setCustomer(id);
                            entry.getSavedStateHandle().remove(CustomerEditFragment.RESULT_NEW_CUSTOMER_ID);
                            showCustomerName();
                        }
                    });
        }
    }

    // ---------------------------------------------------------------- setup

    private void bind(View v) {
        tilCustomer = v.findViewById(R.id.til_customer);
        acCustomer = v.findViewById(R.id.ac_customer);
        etDate = v.findViewById(R.id.et_date);
        etValidUntil = v.findViewById(R.id.et_valid_until);
        etProject = v.findViewById(R.id.et_project);
        etLocation = v.findViewById(R.id.et_location);
        etDescription = v.findViewById(R.id.et_description);
        tilDiscount = v.findViewById(R.id.til_discount);
        tilTax = v.findViewById(R.id.til_tax);
        tilTransport = v.findViewById(R.id.til_transport);
        tilAdditional = v.findViewById(R.id.til_additional);
        etDiscount = v.findViewById(R.id.et_discount);
        etTax = v.findViewById(R.id.et_tax);
        etTransport = v.findViewById(R.id.et_transport);
        etAdditionalLabel = v.findViewById(R.id.et_additional_label);
        etAdditional = v.findViewById(R.id.et_additional);
        etNotes = v.findViewById(R.id.et_notes);
        etTerms = v.findViewById(R.id.et_terms);
        chipsTransport = v.findViewById(R.id.chips_transport);
        tvNoItems = v.findViewById(R.id.tv_no_items);
        tvTotalsError = v.findViewById(R.id.tv_totals_error);
        tvBottomTotal = v.findViewById(R.id.tv_bottom_total);
        totalsContainer = v.findViewById(R.id.totals_container);
        btnSave = v.findViewById(R.id.btn_save);

        // Plain text fields only mark the form as edited.
        TextWatcher dirtyWatcher = simpleWatcher(() -> {
            if (!filling) vm.markDirty();
        });
        for (TextInputEditText et : new TextInputEditText[]{etProject, etLocation, etDescription,
                etAdditionalLabel, etNotes, etTerms}) {
            et.addTextChangedListener(dirtyWatcher);
        }
    }

    private void setupItems(View v) {
        RecyclerView rv = v.findViewById(R.id.rv_items);
        rv.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new QuotationLineAdapter(true, new QuotationLineAdapter.Listener() {
            @Override
            public void onEdit(int index) {
                QuotationItem it = vm.getItem(index);
                if (it != null) showItemDialog(index, it, it.isOptional);
            }

            @Override
            public void onMore(int index, View anchor) {
                PopupMenu menu = new PopupMenu(requireContext(), anchor);
                menu.getMenu().add(0, 1, 0, R.string.action_edit);
                menu.getMenu().add(0, 2, 1, R.string.move_up);
                menu.getMenu().add(0, 3, 2, R.string.move_down);
                menu.getMenu().add(0, 4, 3, R.string.remove);
                menu.setOnMenuItemClickListener(mi -> {
                    switch (mi.getItemId()) {
                        case 1: onEdit(index); return true;
                        case 2: vm.moveItem(index, -1); return true;
                        case 3: vm.moveItem(index, 1); return true;
                        case 4: vm.removeItem(index); return true;
                        default: return false;
                    }
                });
                menu.show();
            }

            @Override
            public void onDelete(int index) {
                vm.removeItem(index);
                android.widget.Toast.makeText(requireContext(), R.string.item_removed, android.widget.Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onSelectedChanged(int index, boolean selected) {
                vm.setSelected(index, selected);
            }
        });
        rv.setAdapter(adapter);
        v.findViewById(R.id.btn_add_item).setOnClickListener(x -> showItemDialog(-1, null, false));
        v.findViewById(R.id.btn_add_upgrade).setOnClickListener(x -> showItemDialog(-1, null, true));
    }

    private void showItemDialog(int index, @Nullable QuotationItem item, boolean optional) {
        if (getChildFragmentManager().findFragmentByTag(QuotationItemDialog.TAG) != null) return;
        QuotationItemDialog.newInstance(index, item, optional).show(getChildFragmentManager(), QuotationItemDialog.TAG);
    }

    private void setupCustomers(View v) {
        vm.getCustomers().observe(getViewLifecycleOwner(), list -> {
            customerList.clear();
            if (list != null) customerList.addAll(list);
            String[] names = new String[customerList.size()];
            for (int i = 0; i < names.length; i++) {
                Customer c = customerList.get(i);
                names[i] = c.phone.isEmpty() ? c.name : c.name + " · " + c.phone;
            }
            acCustomer.setSimpleItems(names);
            showCustomerName();
        });
        acCustomer.setOnItemClickListener((parent, view, position, id) -> {
            if (position >= 0 && position < customerList.size()) {
                vm.setCustomer(customerList.get(position).id);
                tilCustomer.setError(null);
            }
        });
        v.findViewById(R.id.btn_new_customer).setOnClickListener(x -> {
            Bundle b = new Bundle();
            b.putLong(CustomerListFragment.ARG_CUSTOMER_ID, 0L);
            b.putBoolean(CustomerEditFragment.ARG_RETURN_RESULT, true);
            NavHostFragment.findNavController(this).navigate(R.id.customerEditFragment, b);
        });
    }

    private void showCustomerName() {
        Quotation q = vm.getDraft();
        if (q == null) return;
        for (Customer c : customerList) {
            if (c.id == q.customerId) {
                acCustomer.setText(c.phone.isEmpty() ? c.name : c.name + " · " + c.phone, false);
                return;
            }
        }
    }

    private void setupDates() {
        etDate.setOnClickListener(v -> pickDate(true));
        etValidUntil.setOnClickListener(v -> pickDate(false));
    }

    private void pickDate(boolean quotationDate) {
        Quotation q = vm.getDraft();
        if (q == null) return;
        Long current = quotationDate ? Long.valueOf(q.quotationDate) : q.validUntil;
        boolean invoice = mode == DocumentEditorViewModel.Mode.INVOICE;
        long selection = (current != null ? LocalDate.ofEpochDay(current) : LocalDate.now())
                .atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli();
        MaterialDatePicker<Long> picker = MaterialDatePicker.Builder.datePicker()
                .setTitleText(quotationDate ? (invoice ? R.string.field_invoice_date : R.string.field_quotation_date)
                        : (invoice ? R.string.field_due_date : R.string.field_valid_until))
                .setSelection(selection)
                .build();
        picker.addOnPositiveButtonClickListener(sel -> {
            if (sel == null) return;
            long day = Instant.ofEpochMilli(sel).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay();
            if (quotationDate) {
                vm.setQuotationDate(day);
                etDate.setText(Formatters.date(day));
            } else {
                vm.setValidUntil(day);
                etValidUntil.setText(Formatters.date(day));
            }
        });
        picker.show(getChildFragmentManager(), "date_picker");
    }

    private void setupCharges() {
        TextWatcher chargeWatcher = simpleWatcher(this::pushCharges);
        for (TextInputEditText et : new TextInputEditText[]{etDiscount, etTax, etTransport, etAdditional}) {
            et.addTextChangedListener(chargeWatcher);
        }
        chipsTransport.setOnCheckedStateChangeListener((g, ids) -> {
            TransportType t = selectedTransport();
            tilTransport.setVisibility(t == TransportType.NONE ? View.GONE : View.VISIBLE);
            tilTransport.setHint(t == TransportType.BOTH_WAYS ? R.string.field_transport_one_way
                    : R.string.field_transport_amount);
            pushCharges();
        });
    }

    private TransportType selectedTransport() {
        int id = chipsTransport.getCheckedChipId();
        if (id == R.id.chip_transport_one_way) return TransportType.ONE_WAY;
        if (id == R.id.chip_transport_both) return TransportType.BOTH_WAYS;
        if (id == R.id.chip_transport_custom) return TransportType.CUSTOM;
        return TransportType.NONE;
    }

    /** Parses the charge fields, shows field errors, and sends valid numbers to the ViewModel. */
    private void pushCharges() {
        boolean invalid = false;
        long discount = 0, transport = 0, additional = 0;
        int tax = 0;
        try {
            discount = amountOrZero(etDiscount);
            tilDiscount.setError(null);
        } catch (NumberFormatException e) {
            tilDiscount.setError(getString(R.string.error_amount));
            invalid = true;
        }
        try {
            tax = QuantityUtils.parsePercentBp(text(etTax));
            tilTax.setError(null);
        } catch (NumberFormatException e) {
            tilTax.setError(getString(R.string.error_percent));
            invalid = true;
        }
        TransportType type = selectedTransport();
        try {
            transport = type == TransportType.NONE ? 0 : amountOrZero(etTransport);
            tilTransport.setError(null);
        } catch (NumberFormatException e) {
            tilTransport.setError(getString(R.string.error_amount));
            invalid = true;
        }
        try {
            additional = amountOrZero(etAdditional);
            tilAdditional.setError(null);
        } catch (NumberFormatException e) {
            tilAdditional.setError(getString(R.string.error_amount));
            invalid = true;
        }
        if (!filling) vm.markDirty();
        vm.setCharges(discount, tax, type, transport, additional, invalid);
    }

    private static long amountOrZero(TextInputEditText et) {
        String s = text(et);
        if (s.isEmpty()) return 0;
        long v = MoneyUtils.parseToPaise(s);
        if (v < 0) throw new NumberFormatException("negative");
        return v;
    }

    // ---------------------------------------------------------------- fill & render

    private void fill(Quotation q) {
        // Snapshot first: setting each field triggers pushCharges(), which updates the draft.
        long date = q.quotationDate;
        Long validUntil = q.validUntil;
        String project = q.projectName, location = q.eventLocation, description = q.description;
        long discount = q.discountPaise, additional = q.additionalChargesPaise;
        int taxBp = q.taxRateBp;
        TransportType transportType = q.transportType;
        long transportEntered = vm.getTransportEntered();
        String additionalLabel = q.additionalChargesLabel, notes = q.notes, terms = q.terms;

        filling = true;
        etDate.setText(Formatters.date(date));
        etValidUntil.setText(validUntil == null ? "" : Formatters.date(validUntil));
        etProject.setText(project);
        etLocation.setText(location);
        etDescription.setText(description);
        etDiscount.setText(discount > 0 ? plain(discount) : "");
        etTax.setText(taxBp > 0 ? QuantityUtils.formatPercentBp(taxBp) : "");
        etTransport.setText(transportEntered > 0 ? plain(transportEntered) : "");
        etAdditionalLabel.setText(additionalLabel);
        etAdditional.setText(additional > 0 ? plain(additional) : "");
        etNotes.setText(notes);
        etTerms.setText(terms);
        // Checking the chip last runs pushCharges() once more with every field filled in.
        chipsTransport.check(transportType == TransportType.ONE_WAY ? R.id.chip_transport_one_way
                : transportType == TransportType.BOTH_WAYS ? R.id.chip_transport_both
                : transportType == TransportType.CUSTOM ? R.id.chip_transport_custom : R.id.chip_transport_none);
        tilTransport.setVisibility(transportType == TransportType.NONE ? View.GONE : View.VISIBLE);
        pushCharges();
        filling = false;
    }

    /** Android restores typed text after rotation; that is not a user edit. */
    @Override
    public void onViewStateRestored(@Nullable Bundle savedInstanceState) {
        filling = true;
        super.onViewStateRestored(savedInstanceState);
        filling = false;
    }

    private void renderTotals(DocumentEditorViewModel.TotalsState s) {
        Quotation q = vm.getDraft();
        if (s.totals == null || q == null) {
            totalsContainer.removeAllViews();
            tvTotalsError.setText(s.error);
            tvTotalsError.setVisibility(View.VISIBLE);
            tvBottomTotal.setText("—");
            return;
        }
        tvTotalsError.setVisibility(View.GONE);
        TotalsRenderer.render(totalsContainer, s.totals.subtotalPaise, s.totals.discountPaise, q.taxRateBp,
                s.totals.taxPaise, q.transportType, s.totals.transportPaise, text(etAdditionalLabel),
                s.totals.additionalPaise, s.totals.grandTotalPaise, s.totals.optionalUnselectedPaise);
        tvBottomTotal.setText(MoneyUtils.format(s.totals.grandTotalPaise));
    }

    // ---------------------------------------------------------------- save / leave

    private void save() {
        Quotation q = vm.getDraft();
        if (q == null) return;
        if (q.customerId <= 0) {
            tilCustomer.setError(getString(R.string.field_customer));
            if (customerList.isEmpty()) {
                new MaterialAlertDialogBuilder(requireContext())
                        .setTitle(R.string.no_customers_for_quote)
                        .setMessage(R.string.add_customer_first_body)
                        .setNegativeButton(android.R.string.cancel, null)
                        .setPositiveButton(R.string.add_customer, (d, w) ->
                                requireView().findViewById(R.id.btn_new_customer).performClick())
                        .show();
            }
            return;
        }
        if (vm.getTotals().getValue() != null && vm.getTotals().getValue().totals == null) {
            Snackbar.make(requireView(), vm.getTotals().getValue().error, Snackbar.LENGTH_LONG).show();
            return;
        }
        vm.setTexts(text(etProject), text(etLocation), text(etDescription), text(etAdditionalLabel),
                text(etNotes), text(etTerms));
        vm.save();
    }

    private void onSaved(RepoResult<Long> r) {
        if (r.isOk() && r.data != null) {
            boolean invoice = mode == DocumentEditorViewModel.Mode.INVOICE;
            Toast.makeText(requireContext(), invoice ? R.string.invoice_saved : R.string.quotation_saved,
                    Toast.LENGTH_SHORT).show();
            backCallback.setEnabled(false);
            NavController nav = NavHostFragment.findNavController(this);
            if (vm.isNew()) {
                Bundle b = new Bundle();
                if (invoice) b.putLong(DocumentEditFragment.ARG_INVOICE_ID, r.data);
                else b.putLong(QuotationListFragment.ARG_QUOTATION_ID, r.data);
                nav.navigate(invoice ? R.id.invoiceDetailFragment : R.id.quotationDetailFragment, b,
                        new NavOptions.Builder().setPopUpTo(invoice ? R.id.invoiceEditFragment
                                : R.id.quotationEditFragment, true).build());
            } else {
                nav.navigateUp();
            }
            return;
        }
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.error_could_not_save)
                .setMessage(r.message)
                .setPositiveButton(android.R.string.ok, null)
                .show();
    }

    private void confirmDiscard() {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.discard_changes_title)
                .setMessage(R.string.discard_changes_generic)
                .setNegativeButton(R.string.keep_editing, null)
                .setPositiveButton(R.string.discard, (d, w) -> leave())
                .show();
    }

    /** 🗑 in the toolbar while editing a saved quotation / invoice. */
    private void setupDeleteMenu(boolean invoice, long docId) {
        android.app.Application app = requireActivity().getApplication();
        requireActivity().addMenuProvider(new androidx.core.view.MenuProvider() {
            @Override
            public void onCreateMenu(@NonNull android.view.Menu menu, @NonNull android.view.MenuInflater inflater) {
                inflater.inflate(R.menu.menu_document_edit, menu);
            }

            @Override
            public boolean onMenuItemSelected(@NonNull android.view.MenuItem item) {
                if (item.getItemId() != R.id.action_delete_document) return false;
                new MaterialAlertDialogBuilder(requireContext())
                        .setTitle(invoice ? R.string.delete_invoice_q : R.string.delete_quotation_q)
                        .setMessage(invoice ? R.string.delete_invoice_body : R.string.delete_quotation_body)
                        .setNegativeButton(android.R.string.cancel, null)
                        .setPositiveButton(R.string.action_delete, (d, w) -> com.businessmanager.utils.AppExecutors.run(
                                () -> invoice ? new com.businessmanager.data.repository.InvoiceRepository(app).deleteSync(docId)
                                        : new com.businessmanager.data.repository.QuotationRepository(app).deleteSync(docId),
                                res -> {
                                    if (!isAdded()) return;
                                    if (!res.isOk()) {
                                        new MaterialAlertDialogBuilder(requireContext()).setMessage(res.message)
                                                .setPositiveButton(android.R.string.ok, null).show();
                                        return;
                                    }
                                    if (invoice) com.businessmanager.notifications.NotificationHelper.cancelForInvoice(app, docId);
                                    android.widget.Toast.makeText(app, invoice ? R.string.invoice_deleted : R.string.quotation_deleted,
                                            android.widget.Toast.LENGTH_SHORT).show();
                                    // Close the editor and the detail screen of the deleted record.
                                    androidx.navigation.NavController nav = NavHostFragment.findNavController(DocumentEditFragment.this);
                                    if (!nav.popBackStack(invoice ? R.id.invoiceDetailFragment : R.id.quotationDetailFragment, true)) {
                                        nav.popBackStack();
                                    }
                                }))
                        .show();
                return true;
            }
        }, getViewLifecycleOwner(), androidx.lifecycle.Lifecycle.State.RESUMED);
    }

    private void leave() {
        backCallback.setEnabled(false);
        NavHostFragment.findNavController(this).navigateUp();
    }

    // ---------------------------------------------------------------- helpers

    private static String plain(long paise) {
        return MoneyUtils.formatPlain(paise).replace(",", "").replace(".00", "");
    }

    private static String text(TextView tv) {
        return tv.getText() == null ? "" : tv.getText().toString().trim();
    }

    private static TextWatcher simpleWatcher(Runnable r) {
        return new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable s) {
                r.run();
            }
        };
    }

}
