package com.businessmanager.ui.quotation;

import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.ActionBar;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.MenuProvider;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.businessmanager.R;
import com.businessmanager.adapters.QuotationAdapter;
import com.businessmanager.adapters.QuotationLineAdapter;
import com.businessmanager.data.entity.BusinessProfile;
import com.businessmanager.data.entity.Customer;
import com.businessmanager.data.entity.Invoice;
import com.businessmanager.data.entity.Quotation;
import com.businessmanager.data.entity.QuotationStatus;
import com.businessmanager.data.model.QuotationWithItems;
import com.businessmanager.data.repository.RepoResult;
import com.businessmanager.pdf.PdfActions;
import com.businessmanager.pdf.PdfFiles;
import com.businessmanager.ui.common.PdfPreviewFragment;
import com.businessmanager.ui.common.TotalsRenderer;
import com.businessmanager.ui.customer.CustomerListFragment;
import com.businessmanager.utils.Formatters;
import com.businessmanager.utils.MoneyUtils;
import com.businessmanager.viewmodel.QuotationDetailViewModel;
import com.businessmanager.viewmodel.QuotationDetailViewModel.PdfPurpose;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.datepicker.CalendarConstraints;
import com.google.android.material.datepicker.DateValidatorPointForward;
import com.google.android.material.datepicker.MaterialDatePicker;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.io.File;
import java.io.IOException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

/**
 * One quotation: items, totals, status, optional-upgrade selection, PDF actions
 * (preview / WhatsApp / Gmail / share / print / save), duplicate, convert and delete.
 */
public class QuotationDetailFragment extends Fragment {

    private QuotationDetailViewModel vm;
    private QuotationLineAdapter adapter;
    private QuotationWithItems current;
    private Customer customer;
    private Invoice converted;
    private BusinessProfile profile;
    private boolean profilePromptShown, closed, deleting;
    /** PDF waiting for the user to pick a save location. */
    private File pendingSave;

    private TextView tvNumber, tvStatus, tvCustomer, tvMeta, tvConverted, tvNotes;
    private MaterialButtonToggleGroup toggleStatus;
    private MaterialButton btnConvert;
    private LinearLayout totals;
    private View cardNotes;
    /** Prevents our own toggle updates from being treated as user taps. */
    private boolean updatingToggle;

    private ActivityResultLauncher<String> saveLauncher;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        saveLauncher = registerForActivityResult(new ActivityResultContracts.CreateDocument("application/pdf"),
                this::onSaveLocationPicked);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_quotation_detail, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        vm = new ViewModelProvider(this).get(QuotationDetailViewModel.class);
        vm.start(requireArguments().getLong(QuotationListFragment.ARG_QUOTATION_ID));

        tvNumber = view.findViewById(R.id.tv_number);
        tvStatus = view.findViewById(R.id.tv_status);
        tvCustomer = view.findViewById(R.id.tv_customer);
        tvMeta = view.findViewById(R.id.tv_meta);
        tvConverted = view.findViewById(R.id.tv_converted);
        tvNotes = view.findViewById(R.id.tv_notes);
        cardNotes = view.findViewById(R.id.card_notes);
        toggleStatus = view.findViewById(R.id.toggle_status);
        btnConvert = view.findViewById(R.id.btn_convert);
        totals = view.findViewById(R.id.totals_container);

        RecyclerView rv = view.findViewById(R.id.rv_items);
        rv.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new QuotationLineAdapter(false, new QuotationLineAdapter.Listener() {
            @Override public void onEdit(int index) { }
            @Override public void onMore(int index, View anchor) { }
            @Override
            public void onSelectedChanged(int index, boolean selected) {
                if (current == null || index >= current.items.size()) return;
                vm.setUpgradeSelected(current.items.get(index).id, selected);
            }
        });
        rv.setAdapter(adapter);

        toggleStatus.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (!isChecked || updatingToggle || current == null) return;
            QuotationStatus s = checkedId == R.id.btn_status_accepted ? QuotationStatus.ACCEPTED
                    : checkedId == R.id.btn_status_rejected ? QuotationStatus.REJECTED : QuotationStatus.PENDING;
            if (s != current.quotation.status) vm.setStatus(s);
        });
        btnConvert.setOnClickListener(v -> confirmConvert());
        tvCustomer.setOnClickListener(v -> openCustomer());

        view.findViewById(R.id.btn_preview).setOnClickListener(v -> pdf(PdfPurpose.PREVIEW));
        view.findViewById(R.id.btn_whatsapp).setOnClickListener(v -> pdf(PdfPurpose.WHATSAPP));
        view.findViewById(R.id.btn_gmail).setOnClickListener(v -> pdf(PdfPurpose.GMAIL));
        view.findViewById(R.id.btn_share).setOnClickListener(v -> pdf(PdfPurpose.SHARE));
        view.findViewById(R.id.btn_print).setOnClickListener(v -> pdf(PdfPurpose.PRINT));

        requireActivity().addMenuProvider(menuProvider, getViewLifecycleOwner(), Lifecycle.State.RESUMED);

        vm.getQuotation().observe(getViewLifecycleOwner(), this::render);
        vm.getCustomer().observe(getViewLifecycleOwner(), c -> {
            customer = c;
            tvCustomer.setText(c == null ? "" : c.name);
        });
        vm.getConvertedInvoice().observe(getViewLifecycleOwner(), inv -> {
            converted = inv;
            if (current != null) render(current);
        });
        vm.getProfile().observe(getViewLifecycleOwner(), p -> profile = p);
        vm.isBusy().observe(getViewLifecycleOwner(), busy -> {
            boolean b = Boolean.TRUE.equals(busy);
            for (int id : new int[]{R.id.btn_preview, R.id.btn_whatsapp, R.id.btn_gmail, R.id.btn_share,
                    R.id.btn_print, R.id.btn_convert}) {
                view.findViewById(id).setEnabled(!b);
            }
        });
        vm.getActionResult().observe(getViewLifecycleOwner(), e -> {
            QuotationDetailViewModel.ActionResult r = e.getIfNotHandled();
            if (r != null) onAction(r);
        });
        vm.getPdfResult().observe(getViewLifecycleOwner(), e -> {
            QuotationDetailViewModel.PdfResult r = e.getIfNotHandled();
            if (r != null) onPdf(r);
        });
    }

    // ---------------------------------------------------------------- render

    private void render(@Nullable QuotationWithItems w) {
        if (w == null) {
            if (closed) return;
            closed = true;
            if (!deleting) Toast.makeText(requireContext(), R.string.quotation_not_found, Toast.LENGTH_SHORT).show();
            NavHostFragment.findNavController(this).navigateUp();
            return;
        }
        current = w;
        Quotation q = w.quotation;
        ActionBar bar = ((AppCompatActivity) requireActivity()).getSupportActionBar();
        if (bar != null) bar.setTitle(q.quotationNumber);

        tvNumber.setText(q.quotationNumber);
        QuotationAdapter.statusPill(tvStatus, q.status, converted != null ? converted.invoiceNumber : null);

        StringBuilder meta = new StringBuilder();
        meta.append("Date: ").append(Formatters.date(q.quotationDate));
        if (q.validUntil != null) {
            meta.append("   ·   Valid until: ").append(Formatters.date(q.validUntil));
            if (q.validUntil < LocalDate.now().toEpochDay() && converted == null) meta.append(" (expired)");
        }
        if (q.projectName != null) meta.append("\n").append(q.projectName);
        if (q.eventLocation != null) meta.append("\n📍 ").append(q.eventLocation);
        if (q.description != null) meta.append("\n").append(q.description);
        tvMeta.setText(meta);

        boolean isConverted = converted != null;
        tvConverted.setVisibility(isConverted ? View.VISIBLE : View.GONE);
        if (isConverted) tvConverted.setText(getString(R.string.converted_locked, converted.invoiceNumber));
        btnConvert.setVisibility(isConverted || q.status == QuotationStatus.REJECTED ? View.GONE : View.VISIBLE);
        for (int i = 0; i < toggleStatus.getChildCount(); i++) toggleStatus.getChildAt(i).setEnabled(!isConverted);

        updatingToggle = true;
        toggleStatus.check(q.status == QuotationStatus.ACCEPTED ? R.id.btn_status_accepted
                : q.status == QuotationStatus.REJECTED ? R.id.btn_status_rejected : R.id.btn_status_pending);
        updatingToggle = false;

        adapter.setItems(w.items);
        adapter.setSelectionEnabled(!isConverted);
        TotalsRenderer.render(totals, q.subtotalPaise, q.discountPaise, q.taxRateBp, q.taxPaise,
                q.transportType, q.transportPaise, q.additionalChargesLabel, q.additionalChargesPaise,
                q.grandTotalPaise, q.optionalUnselectedPaise);

        StringBuilder notes = new StringBuilder();
        if (q.notes != null) notes.append(getString(R.string.field_notes)).append(":\n").append(q.notes);
        if (q.terms != null) {
            if (notes.length() > 0) notes.append("\n\n");
            notes.append(getString(R.string.field_terms)).append(":\n").append(q.terms);
        }
        tvNotes.setText(notes);
        cardNotes.setVisibility(notes.length() == 0 ? View.GONE : View.VISIBLE);
        requireActivity().invalidateOptionsMenu();
    }

    // ---------------------------------------------------------------- PDF

    private void pdf(PdfPurpose purpose) {
        if (!profilePromptShown && (profile == null || profile.businessName.trim().isEmpty())) {
            profilePromptShown = true;
            new MaterialAlertDialogBuilder(requireContext())
                    .setTitle(R.string.profile_needed_title)
                    .setMessage(R.string.profile_needed_body)
                    .setNegativeButton(R.string.continue_anyway, (d, w) -> vm.generatePdf(purpose))
                    .setPositiveButton(R.string.set_up_now, (d, w) ->
                            NavHostFragment.findNavController(this).navigate(R.id.businessProfileFragment))
                    .show();
            return;
        }
        Toast.makeText(requireContext(), R.string.generating_pdf, Toast.LENGTH_SHORT).show();
        vm.generatePdf(purpose);
    }

    private void onPdf(QuotationDetailViewModel.PdfResult r) {
        if (!r.result.isOk() || r.result.data == null) {
            Toast.makeText(requireContext(), r.result.message, Toast.LENGTH_LONG).show();
            return;
        }
        File file = r.result.data;
        String number = current != null ? current.quotation.quotationNumber : file.getName();
        String subject = getString(R.string.title_quotation) + " " + number;
        String message = shareMessage();
        String email = customer != null ? customer.email : null;
        switch (r.purpose) {
            case PREVIEW:
                Bundle b = PdfPreviewFragment.args(file, subject, message, email);
                NavHostFragment.findNavController(this).navigate(R.id.pdfPreviewFragment, b);
                break;
            case WHATSAPP:
                PdfActions.shareWhatsApp(requireContext(), file, subject, message);
                break;
            case GMAIL:
                PdfActions.shareGmail(requireContext(), file, subject, message, email);
                break;
            case PRINT:
                PdfActions.print(requireContext(), file, number);
                break;
            case SAVE:
                pendingSave = file;
                saveLauncher.launch(file.getName());
                break;
            case OPEN:
                PdfActions.openExternal(requireContext(), file);
                break;
            case SHARE:
            default:
                PdfActions.share(requireContext(), file, subject, message);
                break;
        }
    }

    private void onSaveLocationPicked(@Nullable Uri uri) {
        File f = pendingSave;
        pendingSave = null;
        if (uri == null || f == null) return;
        try {
            PdfFiles.copyTo(requireContext(), f, uri);
            Toast.makeText(requireContext(), R.string.pdf_saved, Toast.LENGTH_SHORT).show();
        } catch (IOException e) {
            Toast.makeText(requireContext(), e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private String shareMessage() {
        if (current == null) return "";
        Quotation q = current.quotation;
        String name = customer != null ? customer.name : "";
        String project = q.projectName != null ? q.projectName : "your event";
        String business = profile != null ? profile.businessName : "";
        return getString(R.string.share_message_quotation, name, q.quotationNumber, project,
                MoneyUtils.format(q.grandTotalPaise), business);
    }

    // ---------------------------------------------------------------- actions

    private void confirmConvert() {
        if (current == null) return;
        LocalDate today = LocalDate.now();
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.convert_title)
                .setMessage(getString(R.string.convert_body, Formatters.date(today.toEpochDay())))
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.choose_due_date, (d, w) -> pickDueDate(today))
                .show();
    }

    private void pickDueDate(LocalDate invoiceDate) {
        long start = invoiceDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli();
        long defaultDue = invoiceDate.plusDays(15).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli();
        MaterialDatePicker<Long> picker = MaterialDatePicker.Builder.datePicker()
                .setTitleText(R.string.choose_due_date)
                .setSelection(defaultDue)
                .setCalendarConstraints(new CalendarConstraints.Builder()
                        .setValidator(DateValidatorPointForward.from(start)).build())
                .build();
        picker.addOnPositiveButtonClickListener(sel -> {
            if (sel == null) return;
            LocalDate due = Instant.ofEpochMilli(sel).atZone(ZoneOffset.UTC).toLocalDate();
            vm.convert(invoiceDate, due);
        });
        picker.show(getChildFragmentManager(), "due_date");
    }

    private void onAction(QuotationDetailViewModel.ActionResult r) {
        RepoResult<?> res = r.result;
        if (!res.isOk()) {
            new MaterialAlertDialogBuilder(requireContext())
                    .setMessage(res.message)
                    .setPositiveButton(android.R.string.ok, null)
                    .show();
            if (current != null) render(current); // undo optimistic toggle / checkbox state
            return;
        }
        switch (r.action) {
            case DELETE:
                Toast.makeText(requireContext(), R.string.quotation_deleted, Toast.LENGTH_SHORT).show();
                break; // render(null) leaves the screen
            case DUPLICATE: {
                long newId = (Long) res.data;
                Bundle b = new Bundle();
                b.putLong(QuotationListFragment.ARG_QUOTATION_ID, newId);
                NavHostFragment.findNavController(this).navigate(R.id.quotationDetailFragment, b);
                Toast.makeText(requireContext(), R.string.quotation_copy_created, Toast.LENGTH_SHORT).show();
                break;
            }
            case CONVERT: {
                Toast.makeText(requireContext(), R.string.converted_generic, Toast.LENGTH_SHORT).show();
                Bundle b = new Bundle();
                b.putLong(com.businessmanager.ui.document.DocumentEditFragment.ARG_INVOICE_ID, (Long) res.data);
                NavHostFragment.findNavController(this).navigate(R.id.invoiceDetailFragment, b);
                break;
            }
            default:
                break;
        }
    }

    private void openCustomer() {
        if (customer == null) return;
        Bundle b = new Bundle();
        b.putLong(CustomerListFragment.ARG_CUSTOMER_ID, customer.id);
        NavHostFragment.findNavController(this).navigate(R.id.customerDetailFragment, b);
    }

    private void confirmDelete() {
        if (current == null) return;
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(getString(R.string.delete_quotation_title, current.quotation.quotationNumber))
                .setMessage(R.string.delete_quotation_body)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.action_delete, (d, w) -> {
                    deleting = true;
                    vm.delete();
                })
                .show();
    }

    private final MenuProvider menuProvider = new MenuProvider() {
        @Override
        public void onCreateMenu(@NonNull Menu menu, @NonNull MenuInflater inflater) {
            inflater.inflate(R.menu.menu_quotation_detail, menu);
        }

        @Override
        public void onPrepareMenu(@NonNull Menu menu) {
            boolean isConverted = converted != null;
            MenuItem edit = menu.findItem(R.id.action_edit_quotation);
            if (edit != null) edit.setVisible(!isConverted);
            MenuItem del = menu.findItem(R.id.action_delete_quotation);
            if (del != null) del.setVisible(!isConverted);
        }

        @Override
        public boolean onMenuItemSelected(@NonNull MenuItem item) {
            int id = item.getItemId();
            if (id == R.id.action_edit_quotation) {
                Bundle b = new Bundle();
                b.putLong(QuotationListFragment.ARG_QUOTATION_ID, vm.getQuotationId());
                NavHostFragment.findNavController(QuotationDetailFragment.this).navigate(R.id.quotationEditFragment, b);
                return true;
            } else if (id == R.id.action_duplicate_quotation) {
                vm.duplicate();
                return true;
            } else if (id == R.id.action_save_pdf) {
                pdf(PdfPurpose.SAVE);
                return true;
            } else if (id == R.id.action_open_pdf) {
                pdf(PdfPurpose.OPEN);
                return true;
            } else if (id == R.id.action_delete_quotation) {
                confirmDelete();
                return true;
            }
            return false;
        }
    };
}
