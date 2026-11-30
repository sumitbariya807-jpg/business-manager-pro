package com.businessmanager.data.repository;

import com.businessmanager.data.database.AppDatabase;
import com.businessmanager.data.entity.BusinessProfile;
import com.businessmanager.data.entity.Invoice;

/** Fills default text (terms) from the business profile when a document leaves it empty. */
final class AppDatabaseDefaults {

    private AppDatabaseDefaults() {
    }

    static void applyInvoiceTerms(AppDatabase db, Invoice inv) {
        if (inv.terms == null || inv.terms.trim().isEmpty()) {
            BusinessProfile p = db.businessProfileDao().getNow();
            if (p != null && !p.defaultInvoiceTerms.trim().isEmpty()) {
                inv.terms = p.defaultInvoiceTerms;
            }
        }
    }
}
