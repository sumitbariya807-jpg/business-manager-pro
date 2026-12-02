package com.businessmanager.data.repository;

import android.app.Application;

import androidx.annotation.WorkerThread;
import androidx.lifecycle.LiveData;

import com.businessmanager.data.database.AppDatabase;
import com.businessmanager.data.entity.AuditAction;
import com.businessmanager.data.entity.Invoice;
import com.businessmanager.data.entity.InvoiceItem;
import com.businessmanager.data.entity.InvoiceStatus;
import com.businessmanager.data.entity.TransportType;
import com.businessmanager.data.model.CustomerAmount;
import com.businessmanager.data.model.InvoiceListItem;
import com.businessmanager.data.model.InvoiceWithItems;
import com.businessmanager.utils.BillCalculator;
import com.businessmanager.utils.InvoiceStatusCalculator;
import com.businessmanager.utils.MoneyUtils;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class InvoiceRepository extends BaseRepository {

    public InvoiceRepository(Application app) {
        this(AppDatabase.getInstance(app));
    }

    public InvoiceRepository(AppDatabase db) {
        super(db);
    }

    /** @param status "" for all, or a stored InvoiceStatus name */
    public LiveData<List<InvoiceListItem>> observeList(String query, String status, long fromDay, long toDay) {
        return db.invoiceDao().observeList(query == null ? "" : query.trim(),
                status == null ? "" : status, fromDay, toDay);
    }

    public LiveData<List<InvoiceListItem>> observeOpen() {
        return db.invoiceDao().observeOpen();
    }

    public LiveData<List<InvoiceListItem>> observeForCustomer(long customerId) {
        return db.invoiceDao().observeForCustomer(customerId);
    }

    public LiveData<List<CustomerAmount>> observeOutstandingByCustomer() {
        return db.invoiceDao().observeOutstandingByCustomer();
    }

    public LiveData<InvoiceWithItems> observeWithItems(long id) {
        return db.invoiceDao().observeWithItems(id);
    }

    @WorkerThread
    public InvoiceWithItems getWithItemsSync(long id) {
        return db.invoiceDao().getWithItems(id);
    }

    /** Creates a new invoice directly (not from a quotation). Status DRAFT or UNPAID. */
    @WorkerThread
    public RepoResult<Long> createSync(Invoice inv, List<InvoiceItem> items) {
        return tx(() -> {
            require(inv.id == 0, "Use updateSync for existing invoices");
            inv.quotationId = null;
            AppDatabaseDefaults.applyInvoiceTerms(db, inv);
            return insertNewInTx(inv, items);
        }, "An invoice with this number already exists.");
    }

    /** Shared by createSync and quotation conversion. Must run inside a transaction. */
    long insertNewInTx(Invoice inv, List<InvoiceItem> items) {
        validateAndTotal(inv, items);
        inv.status = inv.status == InvoiceStatus.DRAFT ? InvoiceStatus.DRAFT : InvoiceStatus.UNPAID;
        inv.amountPaidPaise = 0;
        inv.invoiceNumber = NumberGenerator.nextInvoiceNumber(db, LocalDate.ofEpochDay(inv.invoiceDate));
        long now = now();
        inv.createdAt = now;
        inv.updatedAt = now;
        inv.id = db.invoiceDao().insert(inv);
        insertItems(inv.id, items);
        audit("invoice", inv.id, AuditAction.CREATE,
                inv.invoiceNumber + " created, total " + MoneyUtils.format(inv.totalPaise));
        return inv.id;
    }

    /**
     * Edits an invoice. Refused for cancelled invoices, and when the new total would be
     * less than the payments already received.
     */
    @WorkerThread
    public RepoResult<Long> updateSync(Invoice inv, List<InvoiceItem> items) {
        return tx(() -> {
            Invoice existing = db.invoiceDao().getById(inv.id);
            if (existing == null) throw BusinessException.notFound("Invoice no longer exists");
            if (existing.status == InvoiceStatus.CANCELLED) {
                throw BusinessException.conflict("Cancelled invoices cannot be edited");
            }
            validateAndTotal(inv, items);
            long paid = db.paymentDao().sumForInvoice(inv.id);
            if (inv.totalPaise < paid) {
                throw BusinessException.conflict("New total " + MoneyUtils.format(inv.totalPaise)
                        + " is less than the " + MoneyUtils.format(paid) + " already received.");
            }
            if (inv.status == InvoiceStatus.DRAFT && paid > 0) {
                throw BusinessException.conflict("An invoice with payments cannot go back to Draft");
            }
            inv.invoiceNumber = existing.invoiceNumber;
            inv.quotationId = existing.quotationId;
            inv.createdAt = existing.createdAt;
            inv.updatedAt = now();
            inv.amountPaidPaise = paid;
            InvoiceStatus base = inv.status == InvoiceStatus.DRAFT ? InvoiceStatus.DRAFT : InvoiceStatus.UNPAID;
            inv.status = InvoiceStatusCalculator.storedStatus(base, inv.totalPaise, paid);
            db.invoiceDao().update(inv);
            db.invoiceDao().deleteItems(inv.id);
            insertItems(inv.id, items);
            audit("invoice", inv.id, AuditAction.UPDATE,
                    inv.invoiceNumber + " edited, total " + MoneyUtils.format(inv.totalPaise));
            return inv.id;
        }, null);
    }

    /** Draft -> Unpaid (the invoice is now issued and counts as revenue). */
    @WorkerThread
    public RepoResult<Boolean> issueDraftSync(long id) {
        return tx(() -> {
            Invoice inv = db.invoiceDao().getById(id);
            if (inv == null) throw BusinessException.notFound("Invoice no longer exists");
            require(inv.status == InvoiceStatus.DRAFT, "Only draft invoices can be issued");
            db.invoiceDao().updatePaidAndStatus(id, 0, InvoiceStatus.UNPAID.name(), now());
            audit("invoice", id, AuditAction.STATUS_CHANGE, inv.invoiceNumber + " issued");
            return true;
        }, null);
    }

    /**
     * Cancels an invoice: it stays on record but no longer counts as revenue or pending.
     * Refused while payments exist — delete or move those payments first.
     */
    @WorkerThread
    public RepoResult<Boolean> cancelSync(long id, String reason) {
        return tx(() -> {
            Invoice inv = db.invoiceDao().getById(id);
            if (inv == null) throw BusinessException.notFound("Invoice no longer exists");
            if (inv.status == InvoiceStatus.CANCELLED) return true;
            int payments = db.paymentDao().countForInvoice(id);
            if (payments > 0) {
                throw BusinessException.conflict(payments + " payment(s) are recorded against "
                        + inv.invoiceNumber + ". Remove them before cancelling.");
            }
            inv.status = InvoiceStatus.CANCELLED;
            inv.cancelReason = trimToNull(reason);
            inv.updatedAt = now();
            db.invoiceDao().update(inv);
            db.reminderDao().resolveForInvoice(id);
            audit("invoice", id, AuditAction.STATUS_CHANGE, inv.invoiceNumber + " cancelled"
                    + (inv.cancelReason != null ? ": " + inv.cancelReason : ""));
            return true;
        }, null);
    }

    /**
     * Deletes an invoice that has no payments (draft, unpaid or cancelled). An invoice with
     * payments must have its payments deleted first, so received money is never lost silently.
     * Its number is not reused. A quotation it came from can be converted again.
     */
    @WorkerThread
    public RepoResult<Boolean> deleteSync(long id) {
        return tx(() -> {
            Invoice inv = db.invoiceDao().getById(id);
            if (inv == null) throw BusinessException.notFound("Invoice no longer exists");
            if (db.paymentDao().countForInvoice(id) > 0) {
                throw BusinessException.conflict("It has payments recorded. Delete its payments first, or cancel the invoice.");
            }
            db.invoiceDao().delete(inv);
            audit("invoice", id, AuditAction.DELETE, inv.invoiceNumber + " deleted ("
                    + inv.status.name().toLowerCase(java.util.Locale.ENGLISH) + ", " + MoneyUtils.format(inv.totalPaise) + ")");
            return true;
        }, "This invoice has payments recorded, so it cannot be deleted.");
    }

    /**
     * Recalculates amount paid (from the payments table) and the stored status.
     * Called inside every payment transaction.
     */
    void recalculateInTx(long invoiceId) {
        Invoice inv = db.invoiceDao().getById(invoiceId);
        if (inv == null) return;
        long paid = db.paymentDao().sumForInvoice(invoiceId);
        InvoiceStatus status = InvoiceStatusCalculator.storedStatus(inv.status, inv.totalPaise, paid);
        db.invoiceDao().updatePaidAndStatus(invoiceId, paid, status.name(), now());
        if (status == InvoiceStatus.PAID) {
            db.reminderDao().resolveForInvoice(invoiceId);
        } else if (inv.status == InvoiceStatus.PAID) {
            db.reminderDao().unresolveForInvoice(invoiceId); // money is owed again
        }
        if (status != inv.status) {
            audit("invoice", invoiceId, AuditAction.STATUS_CHANGE,
                    inv.invoiceNumber + ": " + inv.status.name() + " -> " + status.name());
        }
    }

    // ------------------------------------------------------------------ helpers

    private void validateAndTotal(Invoice inv, List<InvoiceItem> items) {
        require(db.customerDao().getById(inv.customerId) != null, "Choose a customer");
        require(items != null && !items.isEmpty(), "Add at least one item");
        require(inv.invoiceDate > 0, "Invoice date is required");
        require(inv.dueDate >= inv.invoiceDate, "Due date cannot be before the invoice date");
        for (InvoiceItem it : items) {
            it.itemName = trimToEmpty(it.itemName);
            it.unit = trimToEmpty(it.unit).isEmpty() ? "pcs" : it.unit.trim();
            require(!it.itemName.isEmpty(), "Every item needs a name");
            require(it.quantityMilli > 0, "Quantity of '" + it.itemName + "' must be more than zero");
            require(it.ratePaise >= 0, "Rate of '" + it.itemName + "' cannot be negative");
            require(it.days >= 1 && it.days <= 3650, "Days of '" + it.itemName + "' must be between 1 and 3650");
        }
        if (inv.transportType == TransportType.NONE) {
            inv.transportPaise = 0;
        }
        List<BillCalculator.Line> lines = new ArrayList<>();
        for (InvoiceItem it : items) {
            lines.add(new BillCalculator.SimpleLine(it.quantityMilli, it.ratePaise, false, false, it.days));
        }
        BillCalculator.Totals t = BillCalculator.calculate(lines, inv.discountPaise, inv.taxRateBp,
                inv.transportPaise, inv.additionalChargesPaise);
        inv.subtotalPaise = t.subtotalPaise;
        inv.taxPaise = t.taxPaise;
        inv.totalPaise = t.grandTotalPaise;
        inv.projectName = trimToNull(inv.projectName);
        inv.eventLocation = trimToNull(inv.eventLocation);
        inv.notes = trimToNull(inv.notes);
        inv.terms = trimToNull(inv.terms);
        inv.additionalChargesLabel = trimToNull(inv.additionalChargesLabel);
    }

    private void insertItems(long invoiceId, List<InvoiceItem> items) {
        for (int i = 0; i < items.size(); i++) {
            InvoiceItem it = items.get(i);
            it.id = 0;
            it.invoiceId = invoiceId;
            it.position = i;
            it.amountPaise = BillCalculator.amount(it.quantityMilli, it.ratePaise, it.days);
        }
        db.invoiceDao().insertItems(items);
    }
}
