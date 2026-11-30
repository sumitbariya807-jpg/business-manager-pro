package com.businessmanager.data.database;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;
import androidx.sqlite.db.SupportSQLiteDatabase;

import com.businessmanager.data.dao.AppSettingsDao;
import com.businessmanager.data.dao.AuditLogDao;
import com.businessmanager.data.dao.BusinessProfileDao;
import com.businessmanager.data.dao.CustomerDao;
import com.businessmanager.data.dao.DashboardDao;
import com.businessmanager.data.dao.ExpenseDao;
import com.businessmanager.data.dao.InventoryDao;
import com.businessmanager.data.dao.InvoiceDao;
import com.businessmanager.data.dao.PaymentDao;
import com.businessmanager.data.dao.PurchaseDao;
import com.businessmanager.data.dao.QuotationDao;
import com.businessmanager.data.dao.ReminderDao;
import com.businessmanager.data.dao.SupplierDao;
import com.businessmanager.data.entity.AppSettings;
import com.businessmanager.data.entity.AuditLog;
import com.businessmanager.data.entity.BusinessProfile;
import com.businessmanager.data.entity.Customer;
import com.businessmanager.data.entity.Expense;
import com.businessmanager.data.entity.InventoryItem;
import com.businessmanager.data.entity.InventoryTransaction;
import com.businessmanager.data.entity.Invoice;
import com.businessmanager.data.entity.InvoiceItem;
import com.businessmanager.data.entity.Payment;
import com.businessmanager.data.entity.Purchase;
import com.businessmanager.data.entity.Quotation;
import com.businessmanager.data.entity.QuotationItem;
import com.businessmanager.data.entity.Reminder;
import com.businessmanager.data.entity.Supplier;

/**
 * The single Room database for the whole app (file: business_manager.db).
 *
 * VERSION HISTORY
 *  1 — Phase 1: app_settings
 *  2 — Phase 2: business profile, customers, suppliers, quotations (+items), invoices (+items),
 *                payments, expenses, purchases, inventory (+transactions), reminders, audit log
 *
 * RULE: every time an entity is added or changed, increase {@code version} and add a
 * Migration in {@link Migrations}. We never use fallbackToDestructiveMigration(),
 * because that would silently delete the user's financial records.
 */
@Database(
        entities = {
                AppSettings.class,
                BusinessProfile.class,
                Customer.class,
                Supplier.class,
                Quotation.class,
                QuotationItem.class,
                Invoice.class,
                InvoiceItem.class,
                Payment.class,
                Expense.class,
                InventoryItem.class,
                Purchase.class,
                InventoryTransaction.class,
                Reminder.class,
                AuditLog.class
        },
        version = 2,
        exportSchema = true
)
public abstract class AppDatabase extends RoomDatabase {

    public static final String DATABASE_NAME = "business_manager.db";

    private static volatile AppDatabase instance;

    /** Database schema version, written into backups (keep equal to version above). */
    public static final int SCHEMA_VERSION = 2;

    /**
     * Closes the database so its file can be replaced (restore). The next getInstance()
     * opens it again.
     */
    public static synchronized void closeInstance() {
        synchronized (AppDatabase.class) {
            if (instance != null) {
                instance.close();
                instance = null;
            }
        }
    }

    /** Writes everything from the WAL journal into the main database file (before copying it). */
    public static void checkpoint(Context context) {
        getInstance(context).getOpenHelper().getWritableDatabase().query("PRAGMA wal_checkpoint(TRUNCATE)").close();
    }

    public abstract AppSettingsDao appSettingsDao();

    public abstract BusinessProfileDao businessProfileDao();

    public abstract CustomerDao customerDao();

    public abstract SupplierDao supplierDao();

    public abstract QuotationDao quotationDao();

    public abstract InvoiceDao invoiceDao();

    public abstract PaymentDao paymentDao();

    public abstract ExpenseDao expenseDao();

    public abstract PurchaseDao purchaseDao();

    public abstract InventoryDao inventoryDao();

    public abstract ReminderDao reminderDao();

    public abstract AuditLogDao auditLogDao();

    public abstract DashboardDao dashboardDao();

    public static AppDatabase getInstance(Context context) {
        if (instance == null) {
            synchronized (AppDatabase.class) {
                if (instance == null) {
                    instance = configure(Room.databaseBuilder(
                            context.getApplicationContext(), AppDatabase.class, DATABASE_NAME))
                            .build();
                }
            }
        }
        return instance;
    }

    /** Shared setup, also used by tests with an in-memory database. */
    public static RoomDatabase.Builder<AppDatabase> configure(RoomDatabase.Builder<AppDatabase> builder) {
        return builder
                .addCallback(CREATE_CALLBACK)
                .addMigrations(Migrations.ALL);
    }

    /** Inserts the default single rows the first time the database file is created. */
    static final RoomDatabase.Callback CREATE_CALLBACK = new RoomDatabase.Callback() {
        @Override
        public void onCreate(@NonNull SupportSQLiteDatabase db) {
            super.onCreate(db);
            long now = System.currentTimeMillis();
            db.execSQL("INSERT OR IGNORE INTO app_settings "
                    + "(id, business_name, currency_code, financial_year_start_month, quotation_prefix, "
                    + "invoice_prefix, updated_at, receipt_prefix, next_quotation_seq, next_invoice_seq, "
                    + "next_receipt_seq, default_tax_rate_bp, remind_days_before, remind_on_due_date, "
                    + "daily_overdue_reminders, weekly_overdue_summary, long_pending_days, "
                    + "pin_lock_enabled, biometric_enabled) "
                    + "VALUES (1, '', 'INR', 4, 'QT', 'INV', " + now + ", 'RCPT', 1, 1, 1, 0, 2, 1, 1, 1, 30, 0, 0)");
            db.execSQL("INSERT OR IGNORE INTO business_profile "
                    + "(id, business_name, address, phone, email, gstin, logo_uri, default_quotation_terms, "
                    + "default_invoice_terms, bank_details, updated_at) "
                    + "VALUES (1, '', '', '', '', NULL, NULL, '', '', '', " + now + ")");
        }
    };
}
