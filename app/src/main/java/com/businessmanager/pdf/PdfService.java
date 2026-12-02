package com.businessmanager.pdf;

import android.content.Context;
import android.graphics.Bitmap;

import androidx.annotation.WorkerThread;

import com.businessmanager.data.database.AppDatabase;
import com.businessmanager.data.entity.BusinessProfile;
import com.businessmanager.data.entity.Customer;
import com.businessmanager.data.entity.Invoice;
import com.businessmanager.data.entity.Payment;
import com.businessmanager.data.entity.Quotation;
import com.businessmanager.data.model.InvoiceWithItems;
import com.businessmanager.data.model.PaymentListItem;
import com.businessmanager.data.model.QuotationWithItems;
import com.businessmanager.data.repository.RepoResult;

import java.io.File;
import java.io.IOException;
import java.time.LocalDate;

/** Loads a record from the database and writes its PDF. Every method must run on a background thread. */
public final class PdfService {

    private PdfService() {
    }

    @WorkerThread
    public static RepoResult<File> quotation(Context ctx, long quotationId) {
        AppDatabase db = AppDatabase.getInstance(ctx);
        QuotationWithItems q = db.quotationDao().getWithItems(quotationId);
        if (q == null) return RepoResult.error(RepoResult.Code.NOT_FOUND, "Quotation no longer exists");
        Customer c = db.customerDao().getById(q.quotation.customerId);
        BusinessProfile p = db.businessProfileDao().getNow();
        Bitmap logo = PdfFiles.loadLogo(ctx);
        return write(ctx, DocumentDataFactory.quotation(q.quotation, q.items, c, p, logo != null), logo,
                q.quotation.quotationNumber);
    }

    @WorkerThread
    public static RepoResult<File> invoice(Context ctx, long invoiceId) {
        AppDatabase db = AppDatabase.getInstance(ctx);
        InvoiceWithItems w = db.invoiceDao().getWithItems(invoiceId);
        if (w == null) return RepoResult.error(RepoResult.Code.NOT_FOUND, "Invoice no longer exists");
        Customer c = db.customerDao().getById(w.invoice.customerId);
        BusinessProfile p = db.businessProfileDao().getNow();
        String quotationNumber = null;
        if (w.invoice.quotationId != null) {
            Quotation q = db.quotationDao().getById(w.invoice.quotationId);
            if (q != null) quotationNumber = q.quotationNumber;
        }
        Bitmap logo = PdfFiles.loadLogo(ctx);
        DocumentData d = DocumentDataFactory.invoice(w.invoice, w.items, c, p, logo != null,
                db.paymentDao().getForInvoice(invoiceId),
                quotationNumber, LocalDate.now().toEpochDay());
        return write(ctx, d, logo, w.invoice.invoiceNumber);
    }

    @WorkerThread
    public static RepoResult<File> receipt(Context ctx, long paymentId) {
        AppDatabase db = AppDatabase.getInstance(ctx);
        Payment pay = db.paymentDao().getById(paymentId);
        PaymentListItem item = db.paymentDao().getListItem(paymentId);
        if (pay == null || item == null) return RepoResult.error(RepoResult.Code.NOT_FOUND, "Payment no longer exists");
        Customer c = db.customerDao().getById(pay.customerId);
        BusinessProfile p = db.businessProfileDao().getNow();
        Invoice inv = pay.invoiceId != null ? db.invoiceDao().getById(pay.invoiceId) : null;
        Bitmap logo = PdfFiles.loadLogo(ctx);
        return write(ctx, DocumentDataFactory.receipt(item, pay.notes, c, p, logo != null, inv), logo, pay.receiptNumber);
    }

    /** Writes any prepared document (used for reports). */
    @WorkerThread
    public static RepoResult<File> document(Context ctx, DocumentData data, String fileName) {
        Bitmap logo = PdfFiles.loadLogo(ctx);
        data.hasLogo = logo != null;
        return write(ctx, data, logo, fileName);
    }

    private static RepoResult<File> write(Context ctx, DocumentData data, Bitmap logo, String number) {
        File out = PdfFiles.pdfFile(ctx, number);
        Bitmap signature = data.signatureFor != null && data.allowSignatureImage ? PdfFiles.loadSignature(ctx) : null;
        data.hasSignatureImage = signature != null;
        try {
            new AndroidPdfWriter().signature(signature).write(data, logo, out);
            return RepoResult.ok(out);
        } catch (IOException | RuntimeException e) {
            return RepoResult.error(RepoResult.Code.ERROR, "Could not create the PDF: " + e.getMessage());
        }
    }
}
