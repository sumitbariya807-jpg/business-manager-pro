package com.businessmanager.ui.invoice;

import android.os.Bundle;
import android.text.InputType;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.appcompat.app.ActionBar;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.view.MenuProvider;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.ViewModelProvider;
import androidx.navigation.fragment.NavHostFragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.businessmanager.R;
import com.businessmanager.adapters.QuotationLineAdapter;
import com.businessmanager.adapters.TransactionAdapter;
import com.businessmanager.data.entity.BusinessProfile;
import com.businessmanager.data.entity.Customer;
import com.businessmanager.data.entity.Invoice;
import com.businessmanager.data.entity.InvoiceItem;
import com.businessmanager.data.entity.InvoiceStatus;
import com.businessmanager.data.entity.QuotationItem;
import com.businessmanager.data.model.InvoiceWithItems;
import com.businessmanager.data.model.PaymentListItem;
import com.businessmanager.ui.common.InvoiceStatusUi;
import com.businessmanager.ui.common.PdfFlow;
import com.businessmanager.ui.common.StatusStyle;
import com.businessmanager.ui.common.TotalsRenderer;
import com.businessmanager.ui.customer.CustomerListFragment;
import com.businessmanager.ui.document.DocumentEditFragment;
import com.businessmanager.ui.payment.PaymentEditFragment;
import com.businessmanager.ui.quotation.QuotationListFragment;
import com.businessmanager.utils.Formatters;
import com.businessmanager.utils.InvoiceStatusCalculator;
import com.businessmanager.utils.MoneyUtils;
import com.businessmanager.utils.ReminderMessages;
import com.businessmanager.viewmodel.CustomerDetailViewModel;
import com.businessmanager.viewmodel.InvoiceDetailViewModel;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * One invoice: amounts, status, payments received, items, PDF actions,
 * record payment, WhatsApp reminder, issue / cancel / delete.
 */
public class InvoiceDetailFragment extends Fragment {

    private InvoiceDetailViewModel vm;
    private PdfFlow pdfFlow;
    private InvoiceWithItems current;
    private Customer customer;
    private BusinessProfile profile;
    private boolean closed, deleting;

    private TextView tvNumber, tvStatus, tvCustomer, tvMeta, tvQuotation, tvBanner, tvNotes, tvNoPayments;
    private View cardTotal, cardReceived, cardBalance, cardNotes, btnRecord, btnReminder;
    private LinearLayout totals;
    private QuotationLineAdapter itemsAdapter;
    private TransactionAdapter paymentsAdapter;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        pdfFlow = new PdfFlow(this);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_invoice_detail, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        vm = new ViewModelProvider(this).get(InvoiceDetailViewModel.class);
        vm.start(requireArguments().getLong(DocumentEditFragment.ARG_INVOICE_ID));

        tvNumber = view.findViewById(R.id.tv_number);
        tvStatus = view.findViewById(R.id.tv_status);
        tvCustomer = view.findViewById(R.id.tv_customer);
        tvMeta = view.findViewById(R.id.tv_meta);
        tvQuotation = view.findViewById(R.id.tv_quotation_link);
        tvBanner = view.findViewById(R.id.tv_banner);
        tvNotes = view.findViewById(R.id.tv_notes);
        tvNoPayments = view.findViewById(R.id.tv_no_payments);
        cardTotal = view.findViewById(R.id.card_total);
        cardReceived = view.findViewById(R.id.card_received);
        cardBalance = view.findViewById(R.id.card_balance);
        cardNotes = view.findViewById(R.id.card_notes);
        btnRecord = view.findViewById(R.id.btn_record_payment);
        btnReminder = view.findViewById(R.id.btn_reminder);
        totals = view.findViewById(R.id.totals_container);
        initCard(cardTotal, R.string.label_total, R.drawable.ic_invoice);
        initCard(cardReceived, R.string.label_received, R.drawable.ic_received);
        initCard(cardBalance, R.string.label_balance, R.drawable.ic_pending);

        RecyclerView rvItems = view.findViewById(R.id.rv_items);
        rvItems.setLayoutManager(new LinearLayoutManager(requireContext()));
        itemsAdapter = new QuotationLineAdapter(false, new QuotationLineAdapter.Listener() {
            @Override public void onEdit(int index) { }
            @Override public void onMore(int index, View anchor) { }
            @Override public void onSelectedChanged(int index, boolean selected) { }
        });
        rvItems.setAdapter(itemsAdapter);

        RecyclerView rvPayments = view.findViewById(R.id.rv_payments);
        rvPayments.setLayoutManager(new LinearLayoutManager(requireContext()));
        paymentsAdapter = new TransactionAdapter(item -> {
            Bundle b = new Bundle();
            b.putLong(PaymentEditFragment.ARG_PAYMENT_ID, item.id);
            NavHostFragment.findNavController(this).navigate(R.id.paymentEditFragment, b);
        });
        rvPayments.setAdapter(paymentsAdapter);

        btnRecord.setOnClickListener(v -> recordPayment());
        btnReminder.setOnClickListener(v -> sendReminder());
        tvCustomer.setOnClickListener(v -> {
            if (customer == null) return;
            Bundle b = new Bundle();
            b.putLong(CustomerListFragment.ARG_CUSTOMER_ID, customer.id);
            NavHostFragment.findNavController(this).navigate(R.id.customerDetailFragment, b);
        });
        tvQuotation.setOnClickListener(v -> {
            if (current == null || current.invoice.quotationId == null) return;
            Bundle b = new Bundle();
            b.putLong(QuotationListFragment.ARG_QUOTATION_ID, current.invoice.quotationId);
            NavHostFragment.findNavController(this).navigate(R.id.quotationDetailFragment, b);
        });
        view.findViewById(R.id.btn_preview).setOnClickListener(v -> vm.pdf(PdfFlow.Purpose.PREVIEW));
        view.findViewById(R.id.btn_whatsapp).setOnClickListener(v -> vm.pdf(PdfFlow.Purpose.WHATSAPP));
        view.findViewById(R.id.btn_gmail).setOnClickListener(v -> vm.pdf(PdfFlow.Purpose.GMAIL));
        view.findViewById(R.id.btn_share).setOnClickListener(v -> vm.pdf(PdfFlow.Purpose.SHARE));
        view.findViewById(R.id.btn_print).setOnClickListener(v -> vm.pdf(PdfFlow.Purpose.PRINT));

        requireActivity().addMenuProvider(menuProvider, getViewLifecycleOwner(), Lifecycle.State.RESUMED);

        vm.getInvoice().observe(getViewLifecycleOwner(), this::render);
        vm.getPayments().observe(getViewLifecycleOwner(), this::renderPayments);
        vm.getCustomer().observe(getViewLifecycleOwner(), c -> {
            customer = c;
            tvCustomer.setText(c == null ? "" : c.name);
        });
        vm.getQuotationNumber().observe(getViewLifecycleOwner(), n -> {
            tvQuotation.setVisibility(n == null ? View.GONE : View.VISIBLE);
            if (n != null) tvQuotation.setText(getString(R.string.from_quotation, n));
        });
        vm.getProfile().observe(getViewLifecycleOwner(), p -> profile = p);
        vm.getEvents().observe(getViewLifecycleOwner(), e -> {
            InvoiceDetailViewModel.Event ev = e.getIfNotHandled();
            if (ev != null) onEvent(ev);
        });
    }

    private void initCard(View card, @StringRes int label, @DrawableRes int icon) {
        ((TextView) card.findViewById(R.id.stat_label)).setText(label);
        ((ImageView) card.findViewById(R.id.stat_icon)).setImageResource(icon);
    }

    private void setCard(View card, long paise, int color) {
        TextView v = card.findViewById(R.id.stat_value);
        v.setText(MoneyUtils.format(paise));
        v.setTextColor(ContextCompat.getColor(requireContext(), color));
    }

    // ---------------------------------------------------------------- render

    private void render(@Nullable InvoiceWithItems w) {
        if (w == null) {
            if (closed) return;
            closed = true;
            if (!deleting) Toast.makeText(requireContext(), R.string.invoice_not_found, Toast.LENGTH_SHORT).show();
            NavHostFragment.findNavController(this).navigateUp();
            return;
        }
        current = w;
        Invoice inv = w.invoice;
        long today = LocalDate.now().toEpochDay();
        InvoiceStatus s = InvoiceStatusCalculator.effectiveStatus(inv.status, inv.totalPaise, inv.amountPaidPaise,
                inv.dueDate, today);
        ActionBar bar = ((AppCompatActivity) requireActivity()).getSupportActionBar();
        if (bar != null) bar.setTitle(inv.invoiceNumber);

        tvNumber.setText(inv.invoiceNumber);
        StatusStyle.apply(tvStatus, InvoiceStatusUi.label(requireContext(), s, inv.dueDate, today), InvoiceStatusUi.tone(s));
        StringBuilder meta = new StringBuilder();
        meta.append("Invoice date: ").append(Formatters.date(inv.invoiceDate))
                .append("   ·   Due: ").append(Formatters.date(inv.dueDate));
        if (s == InvoiceStatus.UNPAID || s == InvoiceStatus.PARTIALLY_PAID) {
            long d = inv.dueDate - today;
            meta.append(" (").append(d == 0 ? getString(R.string.due_today) : getString(R.string.due_in_days, (int) d)).append(")");
        }
        if (inv.projectName != null) meta.append("\n").append(inv.projectName);
        if (inv.eventLocation != null) meta.append("\n📍 ").append(inv.eventLocation);
        tvMeta.setText(meta);

        boolean open = inv.status != InvoiceStatus.DRAFT && inv.status != InvoiceStatus.CANCELLED;
        if (inv.status == InvoiceStatus.DRAFT) {
            tvBanner.setVisibility(View.VISIBLE);
            tvBanner.setText(R.string.draft_banner);
        } else if (inv.status == InvoiceStatus.CANCELLED) {
            tvBanner.setVisibility(View.VISIBLE);
            tvBanner.setText(getString(R.string.cancelled_banner)
                    + (inv.cancelReason != null ? "\n" + inv.cancelReason : ""));
        } else {
            tvBanner.setVisibility(View.GONE);
        }
        boolean hasBalance = open && inv.balancePaise() > 0;
        btnRecord.setVisibility(hasBalance ? View.VISIBLE : View.GONE);
        btnReminder.setVisibility(hasBalance ? View.VISIBLE : View.GONE);

        setCard(cardTotal, inv.totalPaise, R.color.bm_on_surface);
        setCard(cardReceived, inv.amountPaidPaise, R.color.bm_positive);
        setCard(cardBalance, open ? inv.balancePaise() : 0, hasBalance ? R.color.bm_negative : R.color.bm_on_surface);

        List<QuotationItem> lines = new ArrayList<>();
        for (InvoiceItem ii : w.items) {
            QuotationItem q = new QuotationItem();
            q.itemName = ii.itemName;
            q.description = ii.description;
            q.quantityMilli = ii.quantityMilli;
            q.unit = ii.unit;
            q.ratePaise = ii.ratePaise;
            q.days = ii.days;
            lines.add(q);
        }
        itemsAdapter.setItems(lines);
        TotalsRenderer.render(totals, inv.subtotalPaise, inv.discountPaise, inv.taxRateBp, inv.taxPaise,
                inv.transportType, inv.transportPaise, inv.additionalChargesLabel, inv.additionalChargesPaise,
                inv.totalPaise, 0);

        StringBuilder notes = new StringBuilder();
        if (inv.notes != null) notes.append(getString(R.string.field_notes)).append(":\n").append(inv.notes);
        if (inv.terms != null) {
            if (notes.length() > 0) notes.append("\n\n");
            notes.append(getString(R.string.field_terms)).append(":\n").append(inv.terms);
        }
        tvNotes.setText(notes);
        cardNotes.setVisibility(notes.length() == 0 ? View.GONE : View.VISIBLE);
        requireActivity().invalidateOptionsMenu();
    }

    private void renderPayments(List<PaymentListItem> list) {
        paymentsAdapter.submitList(CustomerDetailViewModel.mapPayments(list));
        tvNoPayments.setVisibility(list == null || list.isEmpty() ? View.VISIBLE : View.GONE);
    }

    // ---------------------------------------------------------------- actions

    private void recordPayment() {
        if (current == null) return;
        Bundle b = new Bundle();
        b.putLong(PaymentEditFragment.ARG_INVOICE_ID, current.invoice.id);
        b.putLong(PaymentEditFragment.ARG_CUSTOMER_ID, current.invoice.customerId);
        NavHostFragment.findNavController(this).navigate(R.id.paymentEditFragment, b);
    }

    private void sendReminder() {
        if (current == null || customer == null) return;
        Invoice inv = current.invoice;
        String msg = ReminderMessages.whatsApp(customer.name, inv.invoiceNumber, inv.invoiceDate, inv.totalPaise,
                inv.balancePaise(), inv.dueDate, LocalDate.now().toEpochDay(),
                profile != null ? profile.businessName : null, profile != null ? profile.bankDetails : null);
        PdfFlow.whatsAppText(this, customer.phone, msg);
    }

    private void onEvent(InvoiceDetailViewModel.Event ev) {
        if (!ev.result.isOk()) {
            new MaterialAlertDialogBuilder(requireContext())
                    .setMessage(ev.result.message)
                    .setPositiveButton(android.R.string.ok, null)
                    .show();
            return;
        }
        switch (ev.tag) {
            case InvoiceDetailViewModel.PDF:
                onPdf(ev);
                break;
            case InvoiceDetailViewModel.ISSUE:
                Toast.makeText(requireContext(), R.string.invoice_issued, Toast.LENGTH_SHORT).show();
                break;
            case InvoiceDetailViewModel.CANCEL:
                Toast.makeText(requireContext(), R.string.invoice_cancelled, Toast.LENGTH_SHORT).show();
                break;
            case InvoiceDetailViewModel.DELETE:
                Toast.makeText(requireContext(), R.string.invoice_deleted, Toast.LENGTH_SHORT).show();
                break;
            case InvoiceDetailViewModel.RESOLVE:
                Toast.makeText(requireContext(), R.string.reminders_resolved, Toast.LENGTH_SHORT).show();
                break;
            default:
                break;
        }
    }

    private void onPdf(InvoiceDetailViewModel.Event ev) {
        java.io.File f = (java.io.File) ev.result.data;
        if (f == null || current == null) return;
        Invoice inv = current.invoice;
        String subject = getString(R.string.title_invoice) + " " + inv.invoiceNumber;
        String message = getString(R.string.share_message_invoice, customer != null ? customer.name : "",
                inv.invoiceNumber, MoneyUtils.format(inv.totalPaise), MoneyUtils.format(Math.max(0, inv.balancePaise())),
                Formatters.date(inv.dueDate), profile != null ? profile.businessName : "");
        pdfFlow.handle(ev.purpose, f, subject, message, customer != null ? customer.email : null);
    }

    private void confirmCancel() {
        if (current == null) return;
        EditText reason = new EditText(requireContext());
        reason.setHint(getString(R.string.cancel_reason_hint));
        reason.setInputType(InputType.TYPE_CLASS_TEXT);
        FrameLayout box = new FrameLayout(requireContext());
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        box.setPadding(pad, 0, pad, 0);
        box.addView(reason);
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(getString(R.string.cancel_invoice_title, current.invoice.invoiceNumber))
                .setMessage(R.string.cancel_invoice_body)
                .setView(box)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.action_cancel_invoice, (d, w) ->
                        vm.cancel(reason.getText() == null ? null : reason.getText().toString()))
                .show();
    }

    private void confirmDelete() {
        if (current == null) return;
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(getString(R.string.delete_invoice_title, current.invoice.invoiceNumber))
                .setMessage(R.string.delete_invoice_body)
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
            inflater.inflate(R.menu.menu_invoice_detail, menu);
        }

        @Override
        public void onPrepareMenu(@NonNull Menu menu) {
            if (current == null) return;
            InvoiceStatus st = current.invoice.status;
            boolean draft = st == InvoiceStatus.DRAFT, cancelled = st == InvoiceStatus.CANCELLED;
            show(menu, R.id.action_edit_invoice, !cancelled);
            show(menu, R.id.action_issue_invoice, draft);
            show(menu, R.id.action_cancel_invoice, !cancelled);
            show(menu, R.id.action_delete_invoice, current.invoice.amountPaidPaise == 0);
            show(menu, R.id.action_resolve_reminders, !draft && !cancelled && current.invoice.balancePaise() > 0);
        }

        private void show(Menu m, int id, boolean visible) {
            MenuItem i = m.findItem(id);
            if (i != null) i.setVisible(visible);
        }

        @Override
        public boolean onMenuItemSelected(@NonNull MenuItem item) {
            int id = item.getItemId();
            if (id == R.id.action_edit_invoice) {
                Bundle b = new Bundle();
                b.putLong(DocumentEditFragment.ARG_INVOICE_ID, vm.getInvoiceId());
                NavHostFragment.findNavController(InvoiceDetailFragment.this).navigate(R.id.invoiceEditFragment, b);
            } else if (id == R.id.action_issue_invoice) {
                vm.issue();
            } else if (id == R.id.action_cancel_invoice) {
                confirmCancel();
            } else if (id == R.id.action_delete_invoice) {
                confirmDelete();
            } else if (id == R.id.action_resolve_reminders) {
                vm.resolveReminders();
            } else if (id == R.id.action_save_invoice_pdf) {
                vm.pdf(PdfFlow.Purpose.SAVE);
            } else if (id == R.id.action_open_invoice_pdf) {
                vm.pdf(PdfFlow.Purpose.OPEN);
            } else {
                return false;
            }
            return true;
        }
    };
}
