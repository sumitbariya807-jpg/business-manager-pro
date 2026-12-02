package com.businessmanager.viewmodel;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.businessmanager.data.entity.AppSettings;
import com.businessmanager.data.entity.BusinessProfile;
import com.businessmanager.data.entity.Customer;
import com.businessmanager.data.entity.Invoice;
import com.businessmanager.data.entity.InvoiceItem;
import com.businessmanager.data.entity.InvoiceStatus;
import com.businessmanager.data.entity.Quotation;
import com.businessmanager.data.entity.QuotationItem;
import com.businessmanager.data.entity.TransportType;
import com.businessmanager.data.model.InvoiceWithItems;
import com.businessmanager.data.model.QuotationWithItems;
import com.businessmanager.data.repository.CustomerRepository;
import com.businessmanager.data.repository.InvoiceRepository;
import com.businessmanager.data.repository.QuotationRepository;
import com.businessmanager.data.repository.RepoResult;
import com.businessmanager.data.repository.SettingsRepository;
import com.businessmanager.ui.common.SingleEvent;
import com.businessmanager.utils.AppExecutors;
import com.businessmanager.utils.BillCalculator;
import com.businessmanager.utils.TransportCalc;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Holds the quotation OR invoice being edited (header + items) so nothing is lost on rotation,
 * and recalculates the totals live with BillCalculator after every change.
 *
 * Both document types share one in-memory shape: header fields live in a {@link Quotation}
 * object (for invoices: quotationDate = invoice date, validUntil = due date) and lines are
 * {@link QuotationItem}s. They are converted to Invoice / InvoiceItem only when saving.
 */
public class DocumentEditorViewModel extends AndroidViewModel {

    public enum Mode { QUOTATION, INVOICE }

    /** Default validity of a new quotation and default credit period of a new invoice. */
    public static final int DEFAULT_VALID_DAYS = 15;

    public static final class TotalsState {
        @Nullable public final BillCalculator.Totals totals;
        @Nullable public final String error;

        TotalsState(@Nullable BillCalculator.Totals totals, @Nullable String error) {
            this.totals = totals;
            this.error = error;
        }
    }

    private final QuotationRepository quotations;
    private final InvoiceRepository invoices;
    private Mode mode = Mode.QUOTATION;
    /** Invoice only: saved as draft (not yet issued, not counted as revenue). */
    private boolean draftInvoice;
    private boolean existingIsDraft;
    @Nullable private Long linkedQuotationId;
    private final CustomerRepository customers;
    private final SettingsRepository settings;

    private Quotation draft;
    private final ArrayList<QuotationItem> items = new ArrayList<>();
    /** What the user typed as transport amount (one-way amount for BOTH_WAYS). */
    private long transportEntered;
    /** True while a charge field has text that is not a valid number. */
    private boolean chargesInvalid;

    private final MutableLiveData<Quotation> loaded = new MutableLiveData<>();
    private final MutableLiveData<List<QuotationItem>> itemsLive = new MutableLiveData<>();
    private final MutableLiveData<TotalsState> totals = new MutableLiveData<>();
    private final MutableLiveData<Boolean> saving = new MutableLiveData<>(false);
    private final MutableLiveData<SingleEvent<RepoResult<Long>>> saveResult = new MutableLiveData<>();

    private long quotationId = -1;
    private boolean formFilled;
    private boolean dirty;

    public DocumentEditorViewModel(@NonNull Application app) {
        super(app);
        quotations = new QuotationRepository(app);
        invoices = new InvoiceRepository(app);
        customers = new CustomerRepository(app);
        settings = new SettingsRepository(app);
    }

    public void start(Mode mode, long id, long presetCustomerId) {
        if (quotationId == id && this.mode == mode) return;
        this.mode = mode;
        quotationId = id;
        AppExecutors.run(() -> mode == Mode.INVOICE ? loadInvoice(id, presetCustomerId)
                : loadQuotation(id, presetCustomerId), w -> {
            if (w == null) {
                loaded.setValue(null);
                return;
            }
            draft = w.quotation;
            items.clear();
            items.addAll(w.items);
            transportEntered = TransportCalc.entered(draft.transportType, draft.transportPaise);
            publishItems();
            recalc();
            loaded.setValue(draft);
        });
    }

    private QuotationWithItems loadQuotation(long id, long presetCustomerId) {
        if (id > 0) return quotations.getWithItemsSync(id);
        QuotationWithItems w = new QuotationWithItems();
        Quotation q = newHeader(presetCustomerId);
        BusinessProfile p = settings.getProfileSync();
        if (!p.defaultQuotationTerms.trim().isEmpty()) q.terms = p.defaultQuotationTerms;
        w.quotation = q;
        w.items = new ArrayList<>();
        return w;
    }

    /** Loads an invoice into the shared editing shape. */
    @Nullable
    private QuotationWithItems loadInvoice(long id, long presetCustomerId) {
        QuotationWithItems w = new QuotationWithItems();
        w.items = new ArrayList<>();
        if (id <= 0) {
            Quotation q = newHeader(presetCustomerId);
            BusinessProfile p = settings.getProfileSync();
            if (!p.defaultInvoiceTerms.trim().isEmpty()) q.terms = p.defaultInvoiceTerms;
            w.quotation = q;
            return w;
        }
        InvoiceWithItems iw = invoices.getWithItemsSync(id);
        if (iw == null) return null;
        Invoice inv = iw.invoice;
        Quotation q = new Quotation();
        q.id = inv.id;
        q.quotationNumber = inv.invoiceNumber;
        q.customerId = inv.customerId;
        q.quotationDate = inv.invoiceDate;
        q.validUntil = inv.dueDate;
        q.projectName = inv.projectName;
        q.eventLocation = inv.eventLocation;
        q.discountPaise = inv.discountPaise;
        q.taxRateBp = inv.taxRateBp;
        q.transportType = inv.transportType;
        q.transportPaise = inv.transportPaise;
        q.additionalChargesPaise = inv.additionalChargesPaise;
        q.additionalChargesLabel = inv.additionalChargesLabel;
        q.notes = inv.notes;
        q.terms = inv.terms;
        q.createdAt = inv.createdAt;
        existingIsDraft = inv.status == InvoiceStatus.DRAFT;
        draftInvoice = existingIsDraft;
        linkedQuotationId = inv.quotationId;
        for (InvoiceItem ii : iw.items) {
            QuotationItem it = new QuotationItem();
            it.itemName = ii.itemName;
            it.description = ii.description;
            it.quantityMilli = ii.quantityMilli;
            it.unit = ii.unit;
            it.ratePaise = ii.ratePaise;
            it.days = ii.days;
            w.items.add(it);
        }
        w.quotation = q;
        return w;
    }

    private Quotation newHeader(long presetCustomerId) {
        Quotation q = new Quotation();
        LocalDate today = LocalDate.now();
        q.quotationDate = today.toEpochDay();
        q.validUntil = today.plusDays(DEFAULT_VALID_DAYS).toEpochDay();
        q.customerId = presetCustomerId;
        AppSettings s = settings.getSettingsSync();
        q.taxRateBp = s.defaultTaxRateBp;
        return q;
    }

    public Mode getMode() {
        return mode;
    }

    public boolean isDraftInvoice() {
        return draftInvoice;
    }

    /** The draft switch is offered for new invoices and for invoices that are still drafts. */
    public boolean canBeDraft() {
        return mode == Mode.INVOICE && (isNew() || existingIsDraft);
    }

    public void setDraftInvoice(boolean d) {
        if (d != draftInvoice) dirty = true;
        draftInvoice = d;
    }

    public boolean isNew() {
        return quotationId <= 0;
    }

    public LiveData<Quotation> getLoaded() {
        return loaded;
    }

    public LiveData<List<Customer>> getCustomers() {
        return customers.observeActive();
    }

    public LiveData<List<QuotationItem>> getItems() {
        return itemsLive;
    }

    public LiveData<TotalsState> getTotals() {
        return totals;
    }

    public LiveData<Boolean> isSaving() {
        return saving;
    }

    public LiveData<SingleEvent<RepoResult<Long>>> getSaveResult() {
        return saveResult;
    }

    public boolean isFormFilled() {
        return formFilled;
    }

    public void markFormFilled() {
        formFilled = true;
    }

    public boolean isDirty() {
        return dirty;
    }

    public void markDirty() {
        dirty = true;
    }

    @Nullable
    public Quotation getDraft() {
        return draft;
    }

    public long getTransportEntered() {
        return transportEntered;
    }

    // ------------------------------------------------------------------ edits

    public void setCustomer(long customerId) {
        if (draft == null) return;
        if (draft.customerId != customerId) dirty = true;
        draft.customerId = customerId;
    }

    public void setQuotationDate(long epochDay) {
        if (draft == null) return;
        draft.quotationDate = epochDay;
        dirty = true;
    }

    public void setValidUntil(@Nullable Long epochDay) {
        if (draft == null) return;
        draft.validUntil = epochDay;
        dirty = true;
    }

    /** Called whenever a charge field changes. {@code invalid} = some field has bad text. */
    public void setCharges(long discountPaise, int taxBp, TransportType type, long transportEnteredPaise,
                           long additionalPaise, boolean invalid) {
        if (draft == null) return;
        draft.discountPaise = discountPaise;
        draft.taxRateBp = taxBp;
        draft.transportType = type;
        transportEntered = transportEnteredPaise;
        draft.transportPaise = TransportCalc.total(type, transportEnteredPaise);
        draft.additionalChargesPaise = additionalPaise;
        chargesInvalid = invalid;
        recalc();
    }

    /** Text-only fields, copied in just before saving. */
    public void setTexts(String project, String location, String description, String additionalLabel,
                         String notes, String terms) {
        if (draft == null) return;
        draft.projectName = project;
        draft.eventLocation = location;
        draft.description = description;
        draft.additionalChargesLabel = additionalLabel;
        draft.notes = notes;
        draft.terms = terms;
    }

    public void addItem(QuotationItem item) {
        items.add(item);
        changedItems();
    }

    public void updateItem(int index, QuotationItem item) {
        if (index < 0 || index >= items.size()) return;
        item.id = items.get(index).id;
        items.set(index, item);
        changedItems();
    }

    public void removeItem(int index) {
        if (index < 0 || index >= items.size()) return;
        items.remove(index);
        changedItems();
    }

    public void moveItem(int index, int delta) {
        int to = index + delta;
        if (index < 0 || to < 0 || index >= items.size() || to >= items.size()) return;
        Collections.swap(items, index, to);
        changedItems();
    }

    public void setSelected(int index, boolean selected) {
        if (index < 0 || index >= items.size()) return;
        items.get(index).isSelected = selected;
        changedItems();
    }

    @Nullable
    public QuotationItem getItem(int index) {
        return index >= 0 && index < items.size() ? items.get(index) : null;
    }

    private void changedItems() {
        dirty = true;
        publishItems();
        recalc();
    }

    private void publishItems() {
        itemsLive.setValue(new ArrayList<>(items));
    }

    private void recalc() {
        if (draft == null) return;
        if (chargesInvalid) {
            totals.setValue(new TotalsState(null, "Fix the highlighted amounts to see the total"));
            return;
        }
        List<BillCalculator.Line> lines = new ArrayList<>();
        for (QuotationItem it : items) {
            lines.add(new BillCalculator.SimpleLine(it.quantityMilli, it.ratePaise, it.isOptional, it.isSelected, it.days));
        }
        try {
            totals.setValue(new TotalsState(BillCalculator.calculate(lines, draft.discountPaise, draft.taxRateBp,
                    draft.transportPaise, draft.additionalChargesPaise), null));
        } catch (IllegalArgumentException | ArithmeticException e) {
            totals.setValue(new TotalsState(null, e.getMessage()));
        }
    }

    public void save() {
        if (draft == null || Boolean.TRUE.equals(saving.getValue())) return;
        saving.setValue(true);
        // Copies, so a failed save cannot leave half-updated objects behind.
        Quotation q = copy(draft);
        List<QuotationItem> list = new ArrayList<>();
        for (QuotationItem it : items) list.add(copy(it));
        if (mode == Mode.INVOICE) {
            Invoice inv = toInvoice(q);
            List<InvoiceItem> lines = new ArrayList<>();
            for (QuotationItem it : list) {
                InvoiceItem ii = new InvoiceItem();
                ii.itemName = it.itemName;
                ii.description = it.description;
                ii.quantityMilli = it.quantityMilli;
                ii.unit = it.unit;
                ii.ratePaise = it.ratePaise;
                ii.days = it.days;
                lines.add(ii);
            }
            AppExecutors.run(() -> inv.id == 0 ? invoices.createSync(inv, lines) : invoices.updateSync(inv, lines),
                    this::onSaved);
        } else {
            AppExecutors.run(() -> quotations.saveSync(q, list), this::onSaved);
        }
    }

    private void onSaved(RepoResult<Long> r) {
        saving.setValue(false);
        if (r.isOk()) dirty = false;
        saveResult.setValue(new SingleEvent<>(r));
    }

    private Invoice toInvoice(Quotation q) {
        Invoice inv = new Invoice();
        inv.id = q.id;
        inv.customerId = q.customerId;
        inv.quotationId = linkedQuotationId;
        inv.invoiceDate = q.quotationDate;
        inv.dueDate = q.validUntil != null ? q.validUntil : q.quotationDate;
        inv.status = draftInvoice ? InvoiceStatus.DRAFT : InvoiceStatus.UNPAID;
        inv.projectName = q.projectName;
        inv.eventLocation = q.eventLocation;
        inv.discountPaise = q.discountPaise;
        inv.taxRateBp = q.taxRateBp;
        inv.transportType = q.transportType;
        inv.transportPaise = q.transportPaise;
        inv.additionalChargesPaise = q.additionalChargesPaise;
        inv.additionalChargesLabel = q.additionalChargesLabel;
        inv.notes = q.description != null && q.notes != null ? q.description + "\n" + q.notes
                : q.description != null ? q.description : q.notes;
        inv.terms = q.terms;
        inv.createdAt = q.createdAt;
        return inv;
    }

    static Quotation copy(Quotation s) {
        Quotation q = new Quotation();
        q.id = s.id;
        q.quotationNumber = s.quotationNumber;
        q.customerId = s.customerId;
        q.quotationDate = s.quotationDate;
        q.validUntil = s.validUntil;
        q.projectName = s.projectName;
        q.eventLocation = s.eventLocation;
        q.description = s.description;
        q.status = s.status;
        q.discountPaise = s.discountPaise;
        q.taxRateBp = s.taxRateBp;
        q.transportType = s.transportType;
        q.transportPaise = s.transportPaise;
        q.additionalChargesPaise = s.additionalChargesPaise;
        q.additionalChargesLabel = s.additionalChargesLabel;
        q.notes = s.notes;
        q.terms = s.terms;
        q.createdAt = s.createdAt;
        return q;
    }

    public static QuotationItem copy(QuotationItem s) {
        QuotationItem it = new QuotationItem();
        it.id = s.id;
        it.itemName = s.itemName;
        it.description = s.description;
        it.quantityMilli = s.quantityMilli;
        it.unit = s.unit;
        it.ratePaise = s.ratePaise;
        it.days = s.days;
        it.isOptional = s.isOptional;
        it.isSelected = s.isSelected;
        return it;
    }
}
