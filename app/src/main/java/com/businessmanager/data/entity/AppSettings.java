package com.businessmanager.data.entity;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

/**
 * App-wide settings. There is always exactly ONE row, with id = 1.
 *
 * Schema history:
 *  v1 — id, business_name, currency_code, financial_year_start_month, quotation_prefix,
 *       invoice_prefix, updated_at
 *  v2 — receipt_prefix, next_*_seq counters, default tax, reminder preferences, lock flags.
 *
 * business_name is kept only for compatibility with v1; the real business details now
 * live in {@link BusinessProfile}.
 */
@Entity(tableName = "app_settings")
public class AppSettings {

    public static final int SINGLETON_ID = 1;

    @PrimaryKey
    @ColumnInfo(name = "id")
    public int id = SINGLETON_ID;

    /** @deprecated v1 column. Use BusinessProfile.businessName. */
    @NonNull
    @ColumnInfo(name = "business_name")
    public String businessName = "";

    @NonNull
    @ColumnInfo(name = "currency_code")
    public String currencyCode = "INR";

    /** 4 = April (Indian financial year). 1 = January for calendar-year businesses. */
    @ColumnInfo(name = "financial_year_start_month")
    public int financialYearStartMonth = 4;

    @NonNull
    @ColumnInfo(name = "quotation_prefix")
    public String quotationPrefix = "QT";

    @NonNull
    @ColumnInfo(name = "invoice_prefix")
    public String invoicePrefix = "INV";

    @ColumnInfo(name = "updated_at")
    public long updatedAt;

    // ---- v2 ----

    @NonNull
    @ColumnInfo(name = "receipt_prefix")
    public String receiptPrefix = "RCPT";

    /** Next number to use, e.g. 1 -> QT-2026-001. Only ever increases, so numbers never repeat. */
    @ColumnInfo(name = "next_quotation_seq")
    public long nextQuotationSeq = 1;

    @ColumnInfo(name = "next_invoice_seq")
    public long nextInvoiceSeq = 1;

    @ColumnInfo(name = "next_receipt_seq")
    public long nextReceiptSeq = 1;

    /** Default GST rate in basis points: 1800 = 18%. 0 = no tax. */
    @ColumnInfo(name = "default_tax_rate_bp")
    public int defaultTaxRateBp = 0;

    @ColumnInfo(name = "remind_days_before")
    public int remindDaysBefore = 2;

    @ColumnInfo(name = "remind_on_due_date")
    public boolean remindOnDueDate = true;

    @ColumnInfo(name = "daily_overdue_reminders")
    public boolean dailyOverdueReminders = true;

    @ColumnInfo(name = "weekly_overdue_summary")
    public boolean weeklyOverdueSummary = true;

    /** An unpaid invoice older than this many days past due counts as "long pending". */
    @ColumnInfo(name = "long_pending_days")
    public int longPendingDays = 30;

    @ColumnInfo(name = "pin_lock_enabled")
    public boolean pinLockEnabled = false;

    @ColumnInfo(name = "biometric_enabled")
    public boolean biometricEnabled = false;

    public AppSettings() {
    }
}
