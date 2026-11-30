package com.businessmanager.data.repository;

import android.app.Application;

import androidx.annotation.WorkerThread;
import androidx.lifecycle.LiveData;

import com.businessmanager.data.database.AppDatabase;
import com.businessmanager.data.entity.AuditAction;
import com.businessmanager.data.entity.Invoice;
import com.businessmanager.data.entity.InvoiceStatus;
import com.businessmanager.data.entity.Payment;
import com.businessmanager.data.model.PaymentListItem;
import com.businessmanager.utils.MoneyUtils;

import java.time.LocalDate;
import java.util.List;

/**
 * Money received from customers. Every write recalculates the affected invoice's paid amount
 * and status inside the same transaction, so balances can never be out of step.
 */
public class PaymentRepository extends BaseRepository {

    private final InvoiceRepository invoices;

    public PaymentRepository(Application app) {
        this(AppDatabase.getInstance(app));
    }

    public PaymentRepository(AppDatabase db) {
        super(db);
        invoices = new InvoiceRepository(db);
    }

    /** @param mode "" for all, or a PaymentMode name */
    public LiveData<List<PaymentListItem>> observeList(String query, String mode, long fromDay, long toDay) {
        return db.paymentDao().observeList(query == null ? "" : query.trim(), mode == null ? "" : mode,
                fromDay, toDay);
    }

    public LiveData<List<PaymentListItem>> observeForInvoice(long invoiceId) {
        return db.paymentDao().observeForInvoice(invoiceId);
    }

    public LiveData<List<PaymentListItem>> observeForCustomer(long customerId) {
        return db.paymentDao().observeForCustomer(customerId);
    }

    /**
     * Records a payment.
     *
     * @param confirmedNotDuplicate pass false first. If the result code is POSSIBLE_DUPLICATE,
     *                              show the message to the user and, if they confirm, call again with true.
     */
    @WorkerThread
    public RepoResult<Long> recordSync(Payment p, boolean confirmedNotDuplicate) {
        return tx(() -> {
            require(p.id == 0, "Use updateSync for existing payments");
            validate(p, 0, confirmedNotDuplicate);
            long now = now();
            p.receiptNumber = NumberGenerator.nextReceiptNumber(db, LocalDate.ofEpochDay(p.paymentDate));
            p.createdAt = now;
            p.updatedAt = now;
            p.id = db.paymentDao().insert(p);
            if (p.invoiceId != null) {
                invoices.recalculateInTx(p.invoiceId);
            }
            audit("payment", p.id, AuditAction.PAYMENT_RECORDED, describe(p));
            return p.id;
        }, "A payment with this receipt number already exists.");
    }

    @WorkerThread
    public RepoResult<Long> updateSync(Payment p, boolean confirmedNotDuplicate) {
        return tx(() -> {
            Payment old = db.paymentDao().getById(p.id);
            if (old == null) throw BusinessException.notFound("Payment no longer exists");
            long previousOnSameInvoice = (old.invoiceId != null && old.invoiceId.equals(p.invoiceId))
                    ? old.amountPaise : 0;
            validate(p, previousOnSameInvoice, confirmedNotDuplicate);
            p.receiptNumber = old.receiptNumber;
            p.createdAt = old.createdAt;
            p.updatedAt = now();
            db.paymentDao().update(p);
            if (old.invoiceId != null) invoices.recalculateInTx(old.invoiceId);
            if (p.invoiceId != null && !p.invoiceId.equals(old.invoiceId)) invoices.recalculateInTx(p.invoiceId);
            audit("payment", p.id, AuditAction.UPDATE, "Edited: " + describe(p)
                    + " (was " + MoneyUtils.format(old.amountPaise) + ")");
            return p.id;
        }, null);
    }

    @WorkerThread
    public RepoResult<Boolean> deleteSync(long id) {
        return tx(() -> {
            Payment p = db.paymentDao().getById(id);
            if (p == null) throw BusinessException.notFound("Payment no longer exists");
            db.paymentDao().delete(p);
            if (p.invoiceId != null) invoices.recalculateInTx(p.invoiceId);
            audit("payment", id, AuditAction.DELETE, "Deleted: " + describe(p));
            return true;
        }, null);
    }

    private void validate(Payment p, long previousAmountOnSameInvoice, boolean confirmedNotDuplicate) {
        require(p.amountPaise > 0, "Payment amount must be more than zero");
        require(p.paymentDate > 0, "Payment date is required");
        require(p.paymentDate <= todayEpochDay(), "Payment date cannot be in the future");
        require(db.customerDao().getById(p.customerId) != null, "Choose a customer");
        p.transactionReference = trimToNull(p.transactionReference);
        p.notes = trimToNull(p.notes);
        if (p.invoiceId != null) {
            Invoice inv = db.invoiceDao().getById(p.invoiceId);
            if (inv == null) throw BusinessException.notFound("Invoice no longer exists");
            require(inv.customerId == p.customerId, "This invoice belongs to a different customer");
            if (inv.status == InvoiceStatus.CANCELLED || inv.status == InvoiceStatus.DRAFT) {
                throw BusinessException.conflict("Payments can't be recorded against a "
                        + inv.status.name().toLowerCase() + " invoice");
            }
            long balance = inv.totalPaise - db.paymentDao().sumForInvoice(inv.id) + previousAmountOnSameInvoice;
            if (p.amountPaise > balance) {
                throw BusinessException.validation("Amount is more than the pending balance of "
                        + MoneyUtils.format(balance) + " on " + inv.invoiceNumber);
            }
        }
        if (!confirmedNotDuplicate) {
            Payment dup = db.paymentDao().findPossibleDuplicate(p.customerId, p.paymentDate, p.amountPaise,
                    p.transactionReference, p.id);
            if (dup != null) {
                throw new BusinessException(RepoResult.Code.POSSIBLE_DUPLICATE,
                        "A similar payment is already recorded: " + dup.receiptNumber + ", "
                                + MoneyUtils.format(dup.amountPaise) + " on " + LocalDate.ofEpochDay(dup.paymentDate)
                                + ". Record this one anyway?");
            }
        }
    }

    private String describe(Payment p) {
        String inv = "";
        if (p.invoiceId != null) {
            Invoice i = db.invoiceDao().getById(p.invoiceId);
            if (i != null) inv = " against " + i.invoiceNumber;
        }
        return p.receiptNumber + ": " + MoneyUtils.format(p.amountPaise) + " by " + p.mode.name() + inv;
    }
}
