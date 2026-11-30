package com.businessmanager.ui.payment;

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
import com.businessmanager.data.entity.BusinessProfile;
import com.businessmanager.data.entity.Customer;
import com.businessmanager.data.entity.Payment;
import com.businessmanager.data.entity.PaymentMode;
import com.businessmanager.data.model.InvoiceListItem;
import com.businessmanager.data.repository.PaymentRepository;
import com.businessmanager.data.repository.RepoResult;
import com.businessmanager.pdf.PdfService;
import com.businessmanager.ui.common.BaseFormFragment;
import com.businessmanager.ui.common.ChipHelper;
import com.businessmanager.ui.common.DatePickers;
import com.businessmanager.ui.common.Dropdowns;
import com.businessmanager.ui.common.PdfFlow;
import com.businessmanager.utils.AppExecutors;
import com.businessmanager.utils.Formatters;
import com.businessmanager.utils.MoneyUtils;
import com.businessmanager.viewmodel.RecordViewModel;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.io.File;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Record a payment (paymentId = 0) or view / edit an existing one.
 * Optionally pre-filled with an invoice and customer. Warns about possible duplicates
 * and never accepts more than the invoice balance. Existing payments offer receipt PDFs.
 */
public class PaymentEditFragment extends BaseFormFragment {

    public static final String ARG_PAYMENT_ID = "paymentId";
    public static final String ARG_INVOICE_ID = "invoiceId";
    public static final String ARG_CUSTOMER_ID = "customerId";

    private static final String S_CUSTOMER = "customer", S_INVOICE = "invoice", S_DATE = "date", S_MODE = "mode";
    private static final PaymentMode[] MODES = PaymentMode.values();

    /** Everything the form needs, loaded once. */
    private static final class FormData {
        Payment payment;
        List<Customer> customers = new ArrayList<>();
        BusinessProfile profile;
    }

    private RecordViewModel vm;
    private PdfFlow pdfFlow;
    private PaymentRepository repo;
    private FormData data;
    private List<Customer> customerOptions = new ArrayList<>();
    private List<InvoiceListItem> invoiceOptions = new ArrayList<>();

    private TextInputLayout tilCustomer, tilAmount, tilReference;
    private MaterialAutoCompleteTextView acCustomer, acInvoice;
    private TextInputEditText etDate, etAmount, etReference, etNotes;
    private TextView tvInvoiceInfo;
    private MaterialButton btnFull, btnSave;
    private ChipGroup chipsMode;

    private long paymentId;
    /** Application context captured on the main thread for background work. */
    private android.app.Application app;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        pdfFlow = new PdfFlow(this);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_payment_edit, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        Bundle args = getArguments() != null ? getArguments() : new Bundle();
        paymentId = args.getLong(ARG_PAYMENT_ID, 0L);
        long presetInvoice = args.getLong(ARG_INVOICE_ID, 0L);
        long presetCustomer = args.getLong(ARG_CUSTOMER_ID, 0L);
        setTitle(paymentId > 0 ? R.string.title_edit_payment : R.string.title_record_payment);
        app = requireActivity().getApplication();
        repo = new PaymentRepository(app);
        vm = new ViewModelProvider(this).get(RecordViewModel.class);

        tilCustomer = view.findViewById(R.id.til_customer);
        tilAmount = view.findViewById(R.id.til_amount);
        tilReference = view.findViewById(R.id.til_reference);
        acCustomer = view.findViewById(R.id.ac_customer);
        acInvoice = view.findViewById(R.id.ac_invoice);
        etDate = view.findViewById(R.id.et_date);
        etAmount = view.findViewById(R.id.et_amount);
        etReference = view.findViewById(R.id.et_reference);
        etNotes = view.findViewById(R.id.et_notes);
        tvInvoiceInfo = view.findViewById(R.id.tv_invoice_info);
        btnFull = view.findViewById(R.id.btn_full_balance);
        btnSave = view.findViewById(R.id.btn_save);
        chipsMode = view.findViewById(R.id.chips_mode);
        watch(etAmount, etReference, etNotes);

        // Defaults kept in the ViewModel so they survive rotation.
        vm.state.putIfAbsent(S_DATE, LocalDate.now().toEpochDay());
        vm.state.putIfAbsent(S_MODE, PaymentMode.UPI.ordinal());
        if (presetCustomer > 0) vm.state.putIfAbsent(S_CUSTOMER, presetCustomer);
        if (presetInvoice > 0) vm.state.putIfAbsent(S_INVOICE, presetInvoice);

        ChipHelper.setup(chipsMode, Dropdowns.enumLabels(MODES), (Integer) vm.state.get(S_MODE), i -> {
            vm.state.put(S_MODE, i);
            updateReferenceHint();
            markDirty();
        });
        updateReferenceHint();
        etDate.setText(Formatters.date((Long) vm.state.get(S_DATE)));
        etDate.setOnClickListener(v -> DatePickers.pick(this, (Long) vm.state.get(S_DATE), R.string.field_payment_date, d -> {
            vm.state.put(S_DATE, d);
            etDate.setText(Formatters.date(d));
            markDirty();
        }));
        btnFull.setOnClickListener(v -> {
            InvoiceListItem inv = selectedInvoice();
            if (inv != null) etAmount.setText(plain(availableBalance(inv)));
        });
        btnSave.setOnClickListener(v -> save(false));

        vm.load(() -> {
            AppDatabase db = AppDatabase.getInstance(app);
            FormData d = new FormData();
            d.customers.addAll(db.customerDao().getActive());
            d.profile = db.businessProfileDao().getNow();
            if (paymentId > 0) {
                d.payment = db.paymentDao().getById(paymentId);
                if (d.payment != null) {
                    boolean listed = false;
                    for (Customer c : d.customers) listed |= c.id == d.payment.customerId;
                    if (!listed) {
                        Customer c = db.customerDao().getById(d.payment.customerId);
                        if (c != null) d.customers.add(c); // archived customer of an old payment
                    }
                }
            }
            return d;
        });
        vm.<FormData>getRecord().observe(getViewLifecycleOwner(), this::onLoaded);
        vm.isBusy().observe(getViewLifecycleOwner(), b -> btnSave.setEnabled(!Boolean.TRUE.equals(b)));
        vm.getResults().observe(getViewLifecycleOwner(), e -> {
            RecordViewModel.Result r = e.getIfNotHandled();
            if (r != null) onResult(r);
        });
        if (paymentId > 0) {
            requireActivity().addMenuProvider(menuProvider, getViewLifecycleOwner(), Lifecycle.State.RESUMED);
        }
    }

    private void onLoaded(FormData d) {
        data = d;
        if (paymentId > 0 && d.payment == null) {
            Toast.makeText(requireContext(), R.string.error_generic, Toast.LENGTH_SHORT).show();
            leave();
            return;
        }
        if (!vm.isFilled() && d.payment != null) {
            Payment p = d.payment;
            filling = true;
            vm.state.put(S_CUSTOMER, p.customerId);
            if (p.invoiceId != null) vm.state.put(S_INVOICE, p.invoiceId); else vm.state.remove(S_INVOICE);
            vm.state.put(S_DATE, p.paymentDate);
            vm.state.put(S_MODE, p.mode.ordinal());
            etDate.setText(Formatters.date(p.paymentDate));
            etAmount.setText(plain(p.amountPaise));
            etReference.setText(p.transactionReference);
            etNotes.setText(p.notes);
            ChipHelper.setup(chipsMode, Dropdowns.enumLabels(MODES), p.mode.ordinal(), i -> {
                vm.state.put(S_MODE, i);
                updateReferenceHint();
                markDirty();
            });
            updateReferenceHint();
            filling = false;
        }
        vm.markFilled();
        customerOptions = Dropdowns.bind(acCustomer, d.customers, PaymentEditFragment::customerLabel, c -> {
            if (!Long.valueOf(c.id).equals(vm.state.get(S_CUSTOMER))) {
                vm.state.put(S_CUSTOMER, c.id);
                vm.state.remove(S_INVOICE);
                markDirty();
            }
            tilCustomer.setError(null);
            loadInvoices();
        });
        Customer selected = selectedCustomer();
        Dropdowns.show(acCustomer, selected, PaymentEditFragment::customerLabel);
        loadInvoices();
    }

    /** Open invoices of the selected customer (plus this payment's own invoice when editing). */
    private void loadInvoices() {
        Customer c = selectedCustomer();
        if (c == null) {
            Dropdowns.bind(acInvoice, new ArrayList<InvoiceListItem>(), i -> "", i -> { });
            return;
        }
        long customerId = c.id;
        Long ownInvoice = data != null && data.payment != null ? data.payment.invoiceId : null;
        AppExecutors.run(() -> {
            AppDatabase db = AppDatabase.getInstance(app);
            List<InvoiceListItem> list = new ArrayList<>(db.invoiceDao().getOpenForCustomer(customerId));
            if (ownInvoice != null) {
                boolean present = false;
                for (InvoiceListItem i : list) present |= i.id == ownInvoice;
                if (!present) {
                    InvoiceListItem own = db.invoiceDao().getListItem(ownInvoice);
                    if (own != null) list.add(0, own);
                }
            }
            return list;
        }, list -> {
            if (!isAdded()) return;
            List<InvoiceListItem> options = new ArrayList<>();
            options.add(null); // "No invoice (advance)"
            options.addAll(list);
            invoiceOptions = Dropdowns.bind(acInvoice, options, this::invoiceLabel, inv -> {
                if (inv == null) vm.state.remove(S_INVOICE); else vm.state.put(S_INVOICE, inv.id);
                markDirty();
                showInvoiceInfo();
            });
            // Pre-select: the preset/current invoice, or the oldest open one.
            if (!vm.state.containsKey(S_INVOICE) && !list.isEmpty() && paymentId == 0 && !vm.state.containsKey("invoice_chosen")) {
                vm.state.put(S_INVOICE, list.get(0).id);
            }
            vm.state.put("invoice_chosen", true);
            Dropdowns.show(acInvoice, selectedInvoice(), this::invoiceLabel);
            showInvoiceInfo();
        });
    }

    private void showInvoiceInfo() {
        InvoiceListItem inv = selectedInvoice();
        if (inv == null) {
            tvInvoiceInfo.setVisibility(View.GONE);
            btnFull.setVisibility(View.GONE);
            return;
        }
        tvInvoiceInfo.setVisibility(View.VISIBLE);
        tvInvoiceInfo.setText(getString(R.string.invoice_balance_info, MoneyUtils.format(inv.totalPaise),
                MoneyUtils.format(inv.amountPaidPaise), MoneyUtils.format(inv.balancePaise())));
        long available = availableBalance(inv);
        btnFull.setVisibility(available > 0 ? View.VISIBLE : View.GONE);
        if (paymentId == 0 && text(etAmount).isEmpty() && available > 0) {
            filling = true;
            etAmount.setText(plain(available));
            filling = false;
        }
    }

    /** Balance that this payment may cover (when editing, its own old amount is available again). */
    private long availableBalance(InvoiceListItem inv) {
        long own = data != null && data.payment != null && data.payment.invoiceId != null
                && data.payment.invoiceId == inv.id ? data.payment.amountPaise : 0;
        return Math.max(0, inv.balancePaise() + own);
    }

    private String invoiceLabel(InvoiceListItem i) {
        if (i == null) return getString(R.string.no_invoice_advance);
        return i.invoiceNumber + " · " + Formatters.date(i.invoiceDate) + " · balance " + MoneyUtils.format(i.balancePaise());
    }

    private static String customerLabel(Customer c) {
        return c.phone.isEmpty() ? c.name : c.name + " · " + c.phone;
    }

    @Nullable
    private Customer selectedCustomer() {
        Object id = vm.state.get(S_CUSTOMER);
        if (id == null || data == null) return null;
        for (Customer c : data.customers) if (c.id == (Long) id) return c;
        return null;
    }

    @Nullable
    private InvoiceListItem selectedInvoice() {
        Object id = vm.state.get(S_INVOICE);
        if (id == null) return null;
        for (InvoiceListItem i : invoiceOptions) if (i != null && i.id == (Long) id) return i;
        return null;
    }

    private void updateReferenceHint() {
        PaymentMode m = MODES[(Integer) vm.state.get(S_MODE)];
        tilReference.setHint(getString(m == PaymentMode.UPI ? R.string.field_reference_upi
                : m == PaymentMode.CHEQUE ? R.string.field_reference_cheque
                : m == PaymentMode.BANK_TRANSFER ? R.string.field_reference_bank : R.string.field_reference));
    }

    // ---------------------------------------------------------------- save

    private void save(boolean confirmedNotDuplicate) {
        Customer c = selectedCustomer();
        if (c == null) {
            tilCustomer.setError(getString(R.string.choose_customer_first));
            return;
        }
        Long amount = amount(tilAmount, etAmount, true, false);
        if (amount == null) return;
        Payment p = new Payment();
        p.id = paymentId;
        p.customerId = c.id;
        Object inv = vm.state.get(S_INVOICE);
        p.invoiceId = inv == null ? null : (Long) inv;
        p.paymentDate = (Long) vm.state.get(S_DATE);
        p.amountPaise = amount;
        p.mode = MODES[(Integer) vm.state.get(S_MODE)];
        p.transactionReference = textOrNull(etReference);
        p.notes = textOrNull(etNotes);
        vm.run(confirmedNotDuplicate ? "save_confirmed" : "save",
                () -> paymentId == 0 ? repo.recordSync(p, confirmedNotDuplicate) : repo.updateSync(p, confirmedNotDuplicate));
    }

    private void onResult(RecordViewModel.Result r) {
        RepoResult<?> res = r.result;
        if (r.tag.startsWith("save")) {
            if (res.code == RepoResult.Code.POSSIBLE_DUPLICATE) {
                new MaterialAlertDialogBuilder(requireContext())
                        .setTitle(R.string.possible_duplicate_title)
                        .setMessage(res.message)
                        .setNegativeButton(android.R.string.cancel, null)
                        .setPositiveButton(R.string.record_anyway, (d, w) -> save(true))
                        .show();
                return;
            }
            if (!res.isOk()) {
                String msg = res.message == null ? getString(R.string.error_generic) : res.message;
                if (msg.toLowerCase(java.util.Locale.ENGLISH).contains("amount")) tilAmount.setError(msg);
                else new MaterialAlertDialogBuilder(requireContext()).setMessage(msg)
                        .setPositiveButton(android.R.string.ok, null).show();
                return;
            }
            if (paymentId > 0) {
                Toast.makeText(requireContext(), R.string.payment_updated, Toast.LENGTH_SHORT).show();
                leave();
                return;
            }
            long newId = (Long) res.data;
            paymentId = newId;
            String amountText = MoneyUtils.format(MoneyUtils.parseToPaise(text(etAmount)));
            new MaterialAlertDialogBuilder(requireContext())
                    .setTitle(R.string.payment_recorded_title)
                    .setMessage(getString(R.string.payment_recorded_body, amountText))
                    .setCancelable(false)
                    .setNegativeButton(R.string.done, (d, w) -> leave())
                    .setPositiveButton(R.string.share_receipt_whatsapp, (d, w) -> receipt(PdfFlow.Purpose.WHATSAPP, true))
                    .show();
            return;
        }
        if (r.tag.startsWith("receipt")) {
            if (!res.isOk() || res.data == null) {
                Toast.makeText(requireContext(), res.message, Toast.LENGTH_LONG).show();
                return;
            }
            PdfFlow.Purpose purpose = PdfFlow.Purpose.valueOf(r.tag.substring(r.tag.indexOf(':') + 1, r.tag.lastIndexOf(':')));
            File f = (File) res.data;
            Customer c = selectedCustomer();
            String number = f.getName().replace(".pdf", "");
            String msg = getString(R.string.share_message_receipt, c != null ? c.name : "", text(etAmount).isEmpty() ? ""
                    : MoneyUtils.format(MoneyUtils.parseToPaise(text(etAmount))), number,
                    data != null && data.profile != null ? data.profile.businessName : "");
            pdfFlow.handle(purpose, f, number, msg, c != null ? c.email : null);
            if (r.tag.endsWith(":leave")) leave();
            return;
        }
        if ("delete".equals(r.tag)) {
            if (res.isOk()) {
                Toast.makeText(requireContext(), R.string.payment_deleted, Toast.LENGTH_SHORT).show();
                leave();
            } else {
                Toast.makeText(requireContext(), res.message, Toast.LENGTH_LONG).show();
            }
        }
    }

    private void receipt(PdfFlow.Purpose purpose, boolean leaveAfter) {
        long id = paymentId;
        vm.run("receipt:" + purpose.name() + ":" + (leaveAfter ? "leave" : "stay"),
                () -> PdfService.receipt(app, id));
    }

    private final MenuProvider menuProvider = new MenuProvider() {
        @Override
        public void onCreateMenu(@NonNull Menu menu, @NonNull MenuInflater inflater) {
            inflater.inflate(R.menu.menu_payment_edit, menu);
        }

        @Override
        public boolean onMenuItemSelected(@NonNull MenuItem item) {
            int id = item.getItemId();
            if (id == R.id.action_receipt_whatsapp) receipt(PdfFlow.Purpose.WHATSAPP, false);
            else if (id == R.id.action_receipt_preview) receipt(PdfFlow.Purpose.PREVIEW, false);
            else if (id == R.id.action_receipt_share) receipt(PdfFlow.Purpose.SHARE, false);
            else if (id == R.id.action_delete_payment) {
                String number = data != null && data.payment != null ? data.payment.receiptNumber : "";
                new MaterialAlertDialogBuilder(requireContext())
                        .setTitle(getString(R.string.delete_payment_title, number))
                        .setMessage(R.string.delete_payment_body)
                        .setNegativeButton(android.R.string.cancel, null)
                        .setPositiveButton(R.string.action_delete, (d, w) -> vm.run("delete", () -> repo.deleteSync(paymentId)))
                        .show();
            } else return false;
            return true;
        }
    };
}
