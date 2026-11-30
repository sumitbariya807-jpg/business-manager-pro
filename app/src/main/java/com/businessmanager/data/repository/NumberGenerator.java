package com.businessmanager.data.repository;

import com.businessmanager.data.database.AppDatabase;
import com.businessmanager.data.entity.AppSettings;
import com.businessmanager.utils.DocumentNumbers;

import java.time.LocalDate;

/**
 * Allocates quotation, invoice and receipt numbers. MUST be called inside a transaction,
 * so the counter increment is rolled back together with the document if anything fails.
 */
final class NumberGenerator {

    private NumberGenerator() {
    }

    static String nextQuotationNumber(AppDatabase db, LocalDate date) {
        while (true) {
            AppSettings s = settings(db);
            String number = DocumentNumbers.format(s.quotationPrefix, date.getYear(), s.nextQuotationSeq);
            db.appSettingsDao().incrementQuotationSeq();
            if (db.quotationDao().countWithNumber(number) == 0) {
                return number;
            }
        }
    }

    static String nextInvoiceNumber(AppDatabase db, LocalDate date) {
        while (true) {
            AppSettings s = settings(db);
            String number = DocumentNumbers.format(s.invoicePrefix, date.getYear(), s.nextInvoiceSeq);
            db.appSettingsDao().incrementInvoiceSeq();
            if (db.invoiceDao().countWithNumber(number) == 0) {
                return number;
            }
        }
    }

    static String nextReceiptNumber(AppDatabase db, LocalDate date) {
        while (true) {
            AppSettings s = settings(db);
            String number = DocumentNumbers.format(s.receiptPrefix, date.getYear(), s.nextReceiptSeq);
            db.appSettingsDao().incrementReceiptSeq();
            if (db.paymentDao().countWithNumber(number) == 0) {
                return number;
            }
        }
    }

    private static AppSettings settings(AppDatabase db) {
        AppSettings s = db.appSettingsDao().getNow();
        if (s == null) {
            s = new AppSettings();
            db.appSettingsDao().insertIfMissing(s);
        }
        return s;
    }
}
