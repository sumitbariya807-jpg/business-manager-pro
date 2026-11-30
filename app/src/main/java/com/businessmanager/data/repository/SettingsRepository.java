package com.businessmanager.data.repository;

import android.app.Application;

import androidx.annotation.WorkerThread;
import androidx.lifecycle.LiveData;

import com.businessmanager.data.database.AppDatabase;
import com.businessmanager.data.entity.AppSettings;
import com.businessmanager.data.entity.AuditAction;
import com.businessmanager.data.entity.BusinessProfile;

public class SettingsRepository extends BaseRepository {

    public SettingsRepository(Application application) {
        this(AppDatabase.getInstance(application));
    }

    public SettingsRepository(AppDatabase db) {
        super(db);
    }

    public LiveData<AppSettings> observeSettings() {
        return db.appSettingsDao().observe();
    }

    public LiveData<BusinessProfile> observeProfile() {
        return db.businessProfileDao().observe();
    }

    @WorkerThread
    public BusinessProfile getProfileSync() {
        BusinessProfile p = db.businessProfileDao().getNow();
        return p != null ? p : new BusinessProfile();
    }

    @WorkerThread
    public AppSettings getSettingsSync() {
        AppSettings s = db.appSettingsDao().getNow();
        return s != null ? s : new AppSettings();
    }

    @WorkerThread
    public RepoResult<Boolean> saveProfileSync(BusinessProfile p) {
        return tx(() -> {
            p.id = BusinessProfile.SINGLETON_ID;
            p.businessName = trimToEmpty(p.businessName);
            p.address = trimToEmpty(p.address);
            p.phone = trimToEmpty(p.phone);
            p.email = trimToEmpty(p.email);
            p.gstin = trimToNull(p.gstin);
            require(!p.businessName.isEmpty(), "Business name is required");
            require(p.email.isEmpty() || p.email.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+"), "Email address is not valid");
            if (p.gstin != null) {
                p.gstin = p.gstin.toUpperCase();
                require(p.gstin.matches("[0-9A-Z]{15}"), "GSTIN must be 15 letters/digits");
            }
            p.updatedAt = now();
            db.businessProfileDao().save(p);
            audit("settings", 1, AuditAction.UPDATE, "Business profile updated");
            return true;
        }, null);
    }

    @WorkerThread
    public RepoResult<Boolean> saveSettingsSync(AppSettings s) {
        return tx(() -> {
            AppSettings old = db.appSettingsDao().getNow();
            require(old != null, "Settings are missing");
            s.id = AppSettings.SINGLETON_ID;
            require(s.defaultTaxRateBp >= 0 && s.defaultTaxRateBp <= 10_000, "Tax rate must be 0-100%");
            require(s.remindDaysBefore >= 0 && s.remindDaysBefore <= 60, "Reminder days must be 0-60");
            require(!s.quotationPrefix.trim().isEmpty() && !s.invoicePrefix.trim().isEmpty()
                    && !s.receiptPrefix.trim().isEmpty(), "Number prefixes cannot be empty");
            // Counters may only move forward, so numbers are never reused.
            s.nextQuotationSeq = Math.max(s.nextQuotationSeq, old.nextQuotationSeq);
            s.nextInvoiceSeq = Math.max(s.nextInvoiceSeq, old.nextInvoiceSeq);
            s.nextReceiptSeq = Math.max(s.nextReceiptSeq, old.nextReceiptSeq);
            s.updatedAt = now();
            db.appSettingsDao().update(s);
            audit("settings", 1, AuditAction.UPDATE, "App settings updated");
            return true;
        }, null);
    }
}
