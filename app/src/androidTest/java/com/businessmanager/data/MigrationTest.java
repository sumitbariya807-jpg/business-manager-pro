package com.businessmanager.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.database.Cursor;

import androidx.room.Room;
import androidx.room.testing.MigrationTestHelper;
import androidx.sqlite.db.SupportSQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.businessmanager.data.database.AppDatabase;
import com.businessmanager.data.database.Migrations;
import com.businessmanager.data.entity.AppSettings;
import com.businessmanager.data.entity.BusinessProfile;

import org.junit.Rule;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * Proves that a phone which ran Phase 1 (database v1) upgrades to v2 without losing data,
 * and that the result is exactly the schema Room expects.
 */
@RunWith(AndroidJUnit4.class)
public class MigrationTest {

    private static final String TEST_DB = "migration-test.db";

    @Rule
    public MigrationTestHelper helper = new MigrationTestHelper(
            InstrumentationRegistry.getInstrumentation(), AppDatabase.class);

    @Test
    public void migrate1To2KeepsData() throws Exception {
        SupportSQLiteDatabase v1 = helper.createDatabase(TEST_DB, 1);
        v1.execSQL("INSERT INTO app_settings (id, business_name, currency_code, financial_year_start_month, "
                + "quotation_prefix, invoice_prefix, updated_at) VALUES (1, 'Shree Mandap', 'INR', 4, 'QTN', 'BILL', 0)");
        v1.close();

        // Throws if the migrated schema differs from what Room expects for v2.
        SupportSQLiteDatabase v2 = helper.runMigrationsAndValidate(TEST_DB, 2, true, Migrations.MIGRATION_1_2);
        try (Cursor c = v2.query("SELECT business_name FROM business_profile WHERE id = 1")) {
            assertTrue(c.moveToFirst());
            assertEquals("Shree Mandap", c.getString(0));
        }
        v2.close();

        // Open through Room exactly like the app does.
        AppDatabase db = AppDatabase.configure(Room.databaseBuilder(
                InstrumentationRegistry.getInstrumentation().getTargetContext(), AppDatabase.class, TEST_DB)).build();
        AppSettings s = db.appSettingsDao().getNow();
        assertEquals("QTN", s.quotationPrefix);   // kept
        assertEquals("BILL", s.invoicePrefix);    // kept
        assertEquals("RCPT", s.receiptPrefix);    // new default
        assertEquals(1, s.nextInvoiceSeq);
        BusinessProfile p = db.businessProfileDao().getNow();
        assertEquals("Shree Mandap", p.businessName);
        assertEquals(0, db.customerDao().count());
        db.close();
    }

    @Test
    public void migrate2To3AddsOneDayToExistingItems() throws Exception {
        String name = "migration-2-3.db";
        SupportSQLiteDatabase v2 = helper.createDatabase(name, 2);
        v2.execSQL("INSERT INTO customers (id, name, phone, is_archived, created_at, updated_at) VALUES (1, 'Milan Tower', '9800000000', 0, 0, 0)");
        v2.execSQL("INSERT INTO quotations (id, quotation_number, customer_id, quotation_date, status, subtotal_paise, "
                + "discount_paise, tax_rate_bp, tax_paise, transport_type, transport_paise, additional_charges_paise, "
                + "grand_total_paise, optional_unselected_paise, created_at, updated_at) VALUES (1, 'QT-2026-001', 1, 20000, "
                + "'PENDING', 60000, 0, 0, 0, 'FREE', 0, 0, 60000, 0, 0, 0)");
        v2.execSQL("INSERT INTO quotation_items (id, quotation_id, position, item_name, quantity_milli, unit, rate_paise, "
                + "amount_paise, is_optional, is_selected) VALUES (1, 1, 0, 'Chairs', 50000, 'pcs', 1200, 60000, 0, 0)");
        v2.close();

        SupportSQLiteDatabase v3 = helper.runMigrationsAndValidate(name, 3, true, Migrations.MIGRATION_2_3);
        try (Cursor c = v3.query("SELECT days, amount_paise FROM quotation_items WHERE id = 1")) {
            assertTrue(c.moveToFirst());
            assertEquals(1, c.getInt(0));        // existing items = 1 day
            assertEquals(60000, c.getLong(1));   // amount unchanged
        }
        v3.close();
    }
}
