package com.businessmanager.data.repository;

import android.app.Application;

import androidx.annotation.WorkerThread;
import androidx.lifecycle.LiveData;

import com.businessmanager.data.database.AppDatabase;
import com.businessmanager.data.entity.AuditAction;
import com.businessmanager.data.entity.Invoice;
import com.businessmanager.data.entity.InvoiceItem;
import com.businessmanager.data.entity.InvoiceStatus;
import com.businessmanager.data.entity.Quotation;
import com.businessmanager.data.entity.QuotationItem;
import com.businessmanager.data.entity.QuotationStatus;
import com.businessmanager.data.entity.TransportType;
import com.businessmanager.data.model.QuotationListItem;
import com.businessmanager.data.model.QuotationWithItems;
import com.businessmanager.utils.BillCalculator;
import com.businessmanager.utils.MoneyUtils;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class QuotationRepository extends BaseRepository {

    public QuotationRepository(Application app) {
        this(AppDatabase.getInstance(app));
    }

    public QuotationRepository(AppDatabase db) {
        super(db);
    }

    /**
     * @param status "" for all, or a QuotationStatus name
     */
    public LiveData<List<QuotationListItem>> observeList(String query, String status, long fromDay, long toDay) {
        return db.quotationDao().observeList(query == null ? "" : query.trim(),
                status == null ? "" : status, fromDay, toDay);
    }

    public LiveData<List<QuotationListItem>> observeForCustomer(long customerId) {
        return db.quotationDao().observeForCustomer(customerId);
    }

    public LiveData<QuotationWithItems> observeWithItems(long id) {
        return db.quotationDao().observeWithItems(id);
    }

    @WorkerThread
    public QuotationWithItems getWithItemsSync(long id) {
        return db.quotationDao().getWithItems(id);
    }

    /**
     * Creates (id == 0) or updates a quotation with its items, in one transaction.
     * All totals are recalculated here with BillCalculator — values typed in the UI are not trusted.
     */
    @WorkerThread
    public RepoResult<Long> saveSync(Quotation q, List<QuotationItem> items) {
        return tx(() -> saveInTx(q, items), "A quotation with this number already exists.");
    }

    private long saveInTx(Quotation q, List<QuotationItem> items) {
        require(db.customerDao().getById(q.customerId) != null, "Choose a customer");
        require(items != null && !items.isEmpty(), "Add at least one item");
        require(q.quotationDate > 0, "Quotation date is required");
        require(q.validUntil == null || q.validUntil >= q.quotationDate,
                "'Valid until' cannot be before the quotation date");
        boolean hasRegular = false;
        for (QuotationItem it : items) {
            it.itemName = trimToEmpty(it.itemName);
            it.unit = trimToEmpty(it.unit).isEmpty() ? "pcs" : it.unit.trim();
            require(!it.itemName.isEmpty(), "Every item needs a name");
            require(it.quantityMilli > 0, "Quantity of '" + it.itemName + "' must be more than zero");
            require(it.ratePaise >= 0, "Rate of '" + it.itemName + "' cannot be negative");
            require(it.days >= 1 && it.days <= 3650, "Days of '" + it.itemName + "' must be between 1 and 3650");
            if (!it.isOptional) {
                it.isSelected = false;
                hasRegular = true;
            }
        }
        require(hasRegular, "Add at least one item that is not an optional upgrade");
        if (q.transportType == TransportType.NONE) {
            q.transportPaise = 0;
        }
        BillCalculator.Totals t = BillCalculator.calculate(lines(items), q.discountPaise, q.taxRateBp,
                q.transportPaise, q.additionalChargesPaise);
        q.subtotalPaise = t.subtotalPaise;
        q.taxPaise = t.taxPaise;
        q.grandTotalPaise = t.grandTotalPaise;
        q.optionalUnselectedPaise = t.optionalUnselectedPaise;
        q.projectName = trimToNull(q.projectName);
        q.eventLocation = trimToNull(q.eventLocation);
        q.description = trimToNull(q.description);
        q.notes = trimToNull(q.notes);
        q.terms = trimToNull(q.terms);
        q.additionalChargesLabel = trimToNull(q.additionalChargesLabel);

        long now = now();
        q.updatedAt = now;
        if (q.id == 0) {
            q.quotationNumber = NumberGenerator.nextQuotationNumber(db, LocalDate.ofEpochDay(q.quotationDate));
            q.createdAt = now;
            q.id = db.quotationDao().insert(q);
            audit("quotation", q.id, AuditAction.CREATE,
                    q.quotationNumber + " created, total " + MoneyUtils.format(q.grandTotalPaise));
        } else {
            Quotation existing = db.quotationDao().getById(q.id);
            if (existing == null) throw BusinessException.notFound("Quotation no longer exists");
            Invoice inv = db.invoiceDao().getByQuotationId(q.id);
            if (inv != null) {
                throw BusinessException.conflict("Already converted to " + inv.invoiceNumber
                        + ". Edit the invoice instead.");
            }
            q.quotationNumber = existing.quotationNumber;
            q.createdAt = existing.createdAt;
            db.quotationDao().update(q);
            db.quotationDao().deleteItems(q.id);
            audit("quotation", q.id, AuditAction.UPDATE,
                    q.quotationNumber + " edited, total " + MoneyUtils.format(q.grandTotalPaise));
        }
        for (int i = 0; i < items.size(); i++) {
            QuotationItem it = items.get(i);
            it.id = 0;
            it.quotationId = q.id;
            it.position = i;
            it.amountPaise = BillCalculator.lineAmount(lines(it));
        }
        db.quotationDao().insertItems(items);
        return q.id;
    }

    public LiveData<Invoice> observeConvertedInvoice(long quotationId) {
        return db.invoiceDao().observeByQuotationId(quotationId);
    }

    /**
     * Customer chose (or dropped) an optional upgrade: flips the item's selection and
     * recalculates the quotation total in one transaction.
     */
    @WorkerThread
    public RepoResult<Long> setOptionalSelectedSync(long quotationId, long itemId, boolean selected) {
        return tx(() -> {
            QuotationWithItems q = db.quotationDao().getWithItems(quotationId);
            if (q == null) throw BusinessException.notFound("Quotation no longer exists");
            boolean found = false;
            for (QuotationItem it : q.items) {
                if (it.id == itemId) {
                    if (!it.isOptional) throw BusinessException.validation("Only optional upgrades can be toggled");
                    it.isSelected = selected;
                    found = true;
                }
            }
            if (!found) throw BusinessException.notFound("Item no longer exists");
            return saveInTx(q.quotation, q.items);
        }, null);
    }

    /** Copies a quotation (new number, today's date, status PENDING). Returns the new id. */
    @WorkerThread
    public RepoResult<Long> duplicateSync(long id) {
        return tx(() -> {
            QuotationWithItems src = db.quotationDao().getWithItems(id);
            if (src == null) throw BusinessException.notFound("Quotation no longer exists");
            Quotation q = copyHeader(src.quotation);
            q.id = 0;
            q.status = QuotationStatus.PENDING;
            long today = todayEpochDay();
            if (q.validUntil != null) {
                q.validUntil = today + (q.validUntil - q.quotationDate);
            }
            q.quotationDate = today;
            List<QuotationItem> items = new ArrayList<>();
            for (QuotationItem it : src.items) {
                items.add(copyItem(it));
            }
            return saveInTx(q, items);
        }, null);
    }

    @WorkerThread
    public RepoResult<Boolean> updateStatusSync(long id, QuotationStatus status) {
        return tx(() -> {
            Quotation q = db.quotationDao().getById(id);
            if (q == null) throw BusinessException.notFound("Quotation no longer exists");
            if (status != QuotationStatus.ACCEPTED && db.invoiceDao().getByQuotationId(id) != null) {
                throw BusinessException.conflict("This quotation has been invoiced, so it stays Accepted.");
            }
            db.quotationDao().updateStatus(id, status.name(), now());
            audit("quotation", id, AuditAction.STATUS_CHANGE, q.quotationNumber + " marked " + status.name());
            return true;
        }, null);
    }

    /** Deletes a quotation and its items. Converted quotations cannot be deleted. */
    @WorkerThread
    public RepoResult<Boolean> deleteSync(long id) {
        return tx(() -> {
            Quotation q = db.quotationDao().getById(id);
            if (q == null) throw BusinessException.notFound("Quotation no longer exists");
            Invoice inv = db.invoiceDao().getByQuotationId(id);
            if (inv != null) {
                throw BusinessException.conflict("Converted to " + inv.invoiceNumber + ", so it cannot be deleted.");
            }
            db.quotationDao().delete(q);
            audit("quotation", id, AuditAction.DELETE, q.quotationNumber + " deleted");
            return true;
        }, null);
    }

    /**
     * Converts a quotation into ONE invoice. Selected optional upgrades become normal invoice
     * lines; unselected ones are left out. The quotation becomes ACCEPTED.
     * A second conversion is refused (and also blocked by the unique index on invoices.quotation_id),
     * so the same job is never counted as revenue twice.
     */
    @WorkerThread
    public RepoResult<Long> convertToInvoiceSync(long quotationId, LocalDate invoiceDate, LocalDate dueDate) {
        return tx(() -> {
            QuotationWithItems src = db.quotationDao().getWithItems(quotationId);
            if (src == null) throw BusinessException.notFound("Quotation no longer exists");
            Quotation q = src.quotation;
            Invoice existing = db.invoiceDao().getByQuotationId(quotationId);
            if (existing != null) {
                throw BusinessException.conflict("Already converted to " + existing.invoiceNumber);
            }
            if (q.status == QuotationStatus.REJECTED) {
                throw BusinessException.conflict("Rejected quotations cannot be invoiced. Mark it Accepted first.");
            }
            require(!dueDate.isBefore(invoiceDate), "Due date cannot be before the invoice date");

            Invoice inv = new Invoice();
            inv.customerId = q.customerId;
            inv.quotationId = q.id;
            inv.invoiceDate = invoiceDate.toEpochDay();
            inv.dueDate = dueDate.toEpochDay();
            inv.status = InvoiceStatus.UNPAID;
            inv.projectName = q.projectName;
            inv.eventLocation = q.eventLocation;
            inv.discountPaise = q.discountPaise;
            inv.taxRateBp = q.taxRateBp;
            inv.transportType = q.transportType;
            inv.transportPaise = q.transportPaise;
            inv.additionalChargesPaise = q.additionalChargesPaise;
            inv.additionalChargesLabel = q.additionalChargesLabel;
            inv.notes = q.notes;
            AppDatabaseDefaults.applyInvoiceTerms(db, inv);

            List<InvoiceItem> items = new ArrayList<>();
            for (QuotationItem qi : src.items) {
                if (qi.isOptional && !qi.isSelected) continue;
                InvoiceItem ii = new InvoiceItem();
                ii.itemName = qi.isOptional ? qi.itemName + " (upgrade)" : qi.itemName;
                ii.description = qi.description;
                ii.quantityMilli = qi.quantityMilli;
                ii.unit = qi.unit;
                ii.ratePaise = qi.ratePaise;
                ii.days = qi.days;
                items.add(ii);
            }
            long invoiceId = new InvoiceRepository(db).insertNewInTx(inv, items);
            db.quotationDao().updateStatus(q.id, QuotationStatus.ACCEPTED.name(), now());
            audit("quotation", q.id, AuditAction.CONVERTED, q.quotationNumber + " converted to " + inv.invoiceNumber);
            return invoiceId;
        }, "This quotation has already been converted to an invoice.");
    }

    // ------------------------------------------------------------------ helpers

    static List<BillCalculator.Line> lines(List<QuotationItem> items) {
        List<BillCalculator.Line> out = new ArrayList<>();
        for (QuotationItem it : items) out.add(lines(it));
        return out;
    }

    static BillCalculator.Line lines(QuotationItem it) {
        return new BillCalculator.SimpleLine(it.quantityMilli, it.ratePaise, it.isOptional, it.isSelected, it.days);
    }

    private static Quotation copyHeader(Quotation s) {
        Quotation q = new Quotation();
        q.customerId = s.customerId;
        q.quotationDate = s.quotationDate;
        q.validUntil = s.validUntil;
        q.projectName = s.projectName;
        q.eventLocation = s.eventLocation;
        q.description = s.description;
        q.discountPaise = s.discountPaise;
        q.taxRateBp = s.taxRateBp;
        q.transportType = s.transportType;
        q.transportPaise = s.transportPaise;
        q.additionalChargesPaise = s.additionalChargesPaise;
        q.additionalChargesLabel = s.additionalChargesLabel;
        q.notes = s.notes;
        q.terms = s.terms;
        return q;
    }

    private static QuotationItem copyItem(QuotationItem s) {
        QuotationItem it = new QuotationItem();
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
