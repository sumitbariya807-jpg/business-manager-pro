package com.businessmanager.data.database;

import androidx.annotation.NonNull;
import androidx.room.migration.Migration;
import androidx.sqlite.db.SupportSQLiteDatabase;

/**
 * All schema migrations. A migration must produce EXACTLY the tables, columns, foreign keys
 * and indices that Room expects for the new version — Room checks this on first open and
 * throws "Migration didn't properly handle..." if anything differs.
 * MigrationTest (androidTest) verifies every migration on a real device.
 */
public final class Migrations {

    private Migrations() {
    }

    /** v1 (Phase 1: app_settings only) -> v2 (Phase 2: complete business database). */
    public static final Migration MIGRATION_1_2 = new Migration(1, 2) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase db) {
            // ---- app_settings: new columns (existing row gets the defaults) ----
            db.execSQL("ALTER TABLE `app_settings` ADD COLUMN `receipt_prefix` TEXT NOT NULL DEFAULT 'RCPT'");
            db.execSQL("ALTER TABLE `app_settings` ADD COLUMN `next_quotation_seq` INTEGER NOT NULL DEFAULT 1");
            db.execSQL("ALTER TABLE `app_settings` ADD COLUMN `next_invoice_seq` INTEGER NOT NULL DEFAULT 1");
            db.execSQL("ALTER TABLE `app_settings` ADD COLUMN `next_receipt_seq` INTEGER NOT NULL DEFAULT 1");
            db.execSQL("ALTER TABLE `app_settings` ADD COLUMN `default_tax_rate_bp` INTEGER NOT NULL DEFAULT 0");
            db.execSQL("ALTER TABLE `app_settings` ADD COLUMN `remind_days_before` INTEGER NOT NULL DEFAULT 2");
            db.execSQL("ALTER TABLE `app_settings` ADD COLUMN `remind_on_due_date` INTEGER NOT NULL DEFAULT 1");
            db.execSQL("ALTER TABLE `app_settings` ADD COLUMN `daily_overdue_reminders` INTEGER NOT NULL DEFAULT 1");
            db.execSQL("ALTER TABLE `app_settings` ADD COLUMN `weekly_overdue_summary` INTEGER NOT NULL DEFAULT 1");
            db.execSQL("ALTER TABLE `app_settings` ADD COLUMN `long_pending_days` INTEGER NOT NULL DEFAULT 30");
            db.execSQL("ALTER TABLE `app_settings` ADD COLUMN `pin_lock_enabled` INTEGER NOT NULL DEFAULT 0");
            db.execSQL("ALTER TABLE `app_settings` ADD COLUMN `biometric_enabled` INTEGER NOT NULL DEFAULT 0");

            // ---- business_profile (copies the v1 business name) ----
            db.execSQL("CREATE TABLE IF NOT EXISTS `business_profile` (`id` INTEGER NOT NULL, "
                    + "`business_name` TEXT NOT NULL, `address` TEXT NOT NULL, `phone` TEXT NOT NULL, "
                    + "`email` TEXT NOT NULL, `gstin` TEXT, `logo_uri` TEXT, "
                    + "`default_quotation_terms` TEXT NOT NULL, `default_invoice_terms` TEXT NOT NULL, "
                    + "`bank_details` TEXT NOT NULL, `updated_at` INTEGER NOT NULL, PRIMARY KEY(`id`))");
            db.execSQL("INSERT OR IGNORE INTO `business_profile` (`id`, `business_name`, `address`, `phone`, "
                    + "`email`, `gstin`, `logo_uri`, `default_quotation_terms`, `default_invoice_terms`, "
                    + "`bank_details`, `updated_at`) "
                    + "SELECT 1, COALESCE((SELECT `business_name` FROM `app_settings` WHERE `id` = 1), ''), "
                    + "'', '', '', NULL, NULL, '', '', '', " + System.currentTimeMillis());

            // ---- customers ----
            db.execSQL("CREATE TABLE IF NOT EXISTS `customers` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, "
                    + "`name` TEXT NOT NULL, `phone` TEXT NOT NULL, `email` TEXT, `address` TEXT, "
                    + "`company_name` TEXT, `notes` TEXT, `is_archived` INTEGER NOT NULL, "
                    + "`created_at` INTEGER NOT NULL, `updated_at` INTEGER NOT NULL)");
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_customers_name` ON `customers` (`name`)");
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_customers_phone` ON `customers` (`phone`)");

            // ---- suppliers ----
            db.execSQL("CREATE TABLE IF NOT EXISTS `suppliers` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, "
                    + "`name` TEXT NOT NULL, `phone` TEXT, `email` TEXT, `address` TEXT, `gstin` TEXT, "
                    + "`notes` TEXT, `created_at` INTEGER NOT NULL, `updated_at` INTEGER NOT NULL)");
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_suppliers_name` ON `suppliers` (`name`)");

            // ---- quotations ----
            db.execSQL("CREATE TABLE IF NOT EXISTS `quotations` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, "
                    + "`quotation_number` TEXT NOT NULL, `customer_id` INTEGER NOT NULL, "
                    + "`quotation_date` INTEGER NOT NULL, `valid_until` INTEGER, `project_name` TEXT, "
                    + "`event_location` TEXT, `description` TEXT, `status` TEXT NOT NULL, "
                    + "`subtotal_paise` INTEGER NOT NULL, `discount_paise` INTEGER NOT NULL, "
                    + "`tax_rate_bp` INTEGER NOT NULL, `tax_paise` INTEGER NOT NULL, "
                    + "`transport_type` TEXT NOT NULL, `transport_paise` INTEGER NOT NULL, "
                    + "`additional_charges_paise` INTEGER NOT NULL, `additional_charges_label` TEXT, "
                    + "`grand_total_paise` INTEGER NOT NULL, `optional_unselected_paise` INTEGER NOT NULL, "
                    + "`notes` TEXT, `terms` TEXT, `created_at` INTEGER NOT NULL, `updated_at` INTEGER NOT NULL, "
                    + "FOREIGN KEY(`customer_id`) REFERENCES `customers`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT )");
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_quotations_quotation_number` ON `quotations` (`quotation_number`)");
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_quotations_customer_id` ON `quotations` (`customer_id`)");
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_quotations_quotation_date` ON `quotations` (`quotation_date`)");
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_quotations_status` ON `quotations` (`status`)");

            // ---- quotation_items ----
            db.execSQL("CREATE TABLE IF NOT EXISTS `quotation_items` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, "
                    + "`quotation_id` INTEGER NOT NULL, `position` INTEGER NOT NULL, `item_name` TEXT NOT NULL, "
                    + "`description` TEXT, `quantity_milli` INTEGER NOT NULL, `unit` TEXT NOT NULL, "
                    + "`rate_paise` INTEGER NOT NULL, `amount_paise` INTEGER NOT NULL, "
                    + "`is_optional` INTEGER NOT NULL, `is_selected` INTEGER NOT NULL, "
                    + "FOREIGN KEY(`quotation_id`) REFERENCES `quotations`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )");
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_quotation_items_quotation_id` ON `quotation_items` (`quotation_id`)");

            // ---- invoices ----
            db.execSQL("CREATE TABLE IF NOT EXISTS `invoices` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, "
                    + "`invoice_number` TEXT NOT NULL, `customer_id` INTEGER NOT NULL, `quotation_id` INTEGER, "
                    + "`invoice_date` INTEGER NOT NULL, `due_date` INTEGER NOT NULL, `status` TEXT NOT NULL, "
                    + "`project_name` TEXT, `event_location` TEXT, `subtotal_paise` INTEGER NOT NULL, "
                    + "`discount_paise` INTEGER NOT NULL, `tax_rate_bp` INTEGER NOT NULL, `tax_paise` INTEGER NOT NULL, "
                    + "`transport_type` TEXT NOT NULL, `transport_paise` INTEGER NOT NULL, "
                    + "`additional_charges_paise` INTEGER NOT NULL, `additional_charges_label` TEXT, "
                    + "`total_paise` INTEGER NOT NULL, `amount_paid_paise` INTEGER NOT NULL, `notes` TEXT, "
                    + "`terms` TEXT, `cancel_reason` TEXT, `created_at` INTEGER NOT NULL, `updated_at` INTEGER NOT NULL, "
                    + "FOREIGN KEY(`customer_id`) REFERENCES `customers`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT , "
                    + "FOREIGN KEY(`quotation_id`) REFERENCES `quotations`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL )");
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_invoices_invoice_number` ON `invoices` (`invoice_number`)");
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_invoices_customer_id` ON `invoices` (`customer_id`)");
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_invoices_quotation_id` ON `invoices` (`quotation_id`)");
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_invoices_invoice_date` ON `invoices` (`invoice_date`)");
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_invoices_due_date` ON `invoices` (`due_date`)");
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_invoices_status` ON `invoices` (`status`)");

            // ---- invoice_items ----
            db.execSQL("CREATE TABLE IF NOT EXISTS `invoice_items` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, "
                    + "`invoice_id` INTEGER NOT NULL, `position` INTEGER NOT NULL, `item_name` TEXT NOT NULL, "
                    + "`description` TEXT, `quantity_milli` INTEGER NOT NULL, `unit` TEXT NOT NULL, "
                    + "`rate_paise` INTEGER NOT NULL, `amount_paise` INTEGER NOT NULL, "
                    + "FOREIGN KEY(`invoice_id`) REFERENCES `invoices`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )");
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_invoice_items_invoice_id` ON `invoice_items` (`invoice_id`)");

            // ---- payments ----
            db.execSQL("CREATE TABLE IF NOT EXISTS `payments` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, "
                    + "`receipt_number` TEXT NOT NULL, `customer_id` INTEGER NOT NULL, `invoice_id` INTEGER, "
                    + "`payment_date` INTEGER NOT NULL, `amount_paise` INTEGER NOT NULL, `mode` TEXT NOT NULL, "
                    + "`transaction_reference` TEXT, `notes` TEXT, `created_at` INTEGER NOT NULL, "
                    + "`updated_at` INTEGER NOT NULL, "
                    + "FOREIGN KEY(`customer_id`) REFERENCES `customers`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT , "
                    + "FOREIGN KEY(`invoice_id`) REFERENCES `invoices`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT )");
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_payments_receipt_number` ON `payments` (`receipt_number`)");
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_payments_customer_id` ON `payments` (`customer_id`)");
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_payments_invoice_id` ON `payments` (`invoice_id`)");
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_payments_payment_date` ON `payments` (`payment_date`)");

            // ---- expenses ----
            db.execSQL("CREATE TABLE IF NOT EXISTS `expenses` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, "
                    + "`title` TEXT NOT NULL, `category` TEXT NOT NULL, `amount_paise` INTEGER NOT NULL, "
                    + "`expense_date` INTEGER NOT NULL, `payment_mode` TEXT NOT NULL, `description` TEXT, "
                    + "`receipt_uri` TEXT, `vendor_name` TEXT, `supplier_id` INTEGER, "
                    + "`created_at` INTEGER NOT NULL, `updated_at` INTEGER NOT NULL, "
                    + "FOREIGN KEY(`supplier_id`) REFERENCES `suppliers`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL )");
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_expenses_supplier_id` ON `expenses` (`supplier_id`)");
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_expenses_expense_date` ON `expenses` (`expense_date`)");
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_expenses_category` ON `expenses` (`category`)");

            // ---- inventory_items ----
            db.execSQL("CREATE TABLE IF NOT EXISTS `inventory_items` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, "
                    + "`name` TEXT NOT NULL, `category` TEXT, `unit` TEXT NOT NULL, "
                    + "`total_qty_milli` INTEGER NOT NULL, `available_qty_milli` INTEGER NOT NULL, "
                    + "`borrowed_qty_milli` INTEGER NOT NULL, `rented_qty_milli` INTEGER NOT NULL, "
                    + "`damaged_qty_milli` INTEGER NOT NULL, `purchase_price_paise` INTEGER NOT NULL, "
                    + "`rental_rate_paise` INTEGER NOT NULL, `notes` TEXT, `created_at` INTEGER NOT NULL, "
                    + "`updated_at` INTEGER NOT NULL)");
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_inventory_items_name` ON `inventory_items` (`name`)");

            // ---- purchases ----
            db.execSQL("CREATE TABLE IF NOT EXISTS `purchases` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, "
                    + "`item_name` TEXT NOT NULL, `category` TEXT NOT NULL, `quantity_milli` INTEGER NOT NULL, "
                    + "`unit` TEXT NOT NULL, `rate_paise` INTEGER NOT NULL, `total_paise` INTEGER NOT NULL, "
                    + "`supplier_id` INTEGER, `vendor_name` TEXT, `purchase_date` INTEGER NOT NULL, "
                    + "`accounting_type` TEXT NOT NULL, `amount_paid_paise` INTEGER NOT NULL, "
                    + "`attachment_uri` TEXT, `inventory_item_id` INTEGER, `notes` TEXT, "
                    + "`created_at` INTEGER NOT NULL, `updated_at` INTEGER NOT NULL, "
                    + "FOREIGN KEY(`supplier_id`) REFERENCES `suppliers`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL , "
                    + "FOREIGN KEY(`inventory_item_id`) REFERENCES `inventory_items`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL )");
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_purchases_supplier_id` ON `purchases` (`supplier_id`)");
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_purchases_inventory_item_id` ON `purchases` (`inventory_item_id`)");
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_purchases_purchase_date` ON `purchases` (`purchase_date`)");
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_purchases_category` ON `purchases` (`category`)");

            // ---- inventory_transactions ----
            db.execSQL("CREATE TABLE IF NOT EXISTS `inventory_transactions` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, "
                    + "`inventory_item_id` INTEGER NOT NULL, `type` TEXT NOT NULL, `quantity_milli` INTEGER NOT NULL, "
                    + "`transaction_date` INTEGER NOT NULL, `purchase_id` INTEGER, `notes` TEXT, "
                    + "`created_at` INTEGER NOT NULL, "
                    + "FOREIGN KEY(`inventory_item_id`) REFERENCES `inventory_items`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , "
                    + "FOREIGN KEY(`purchase_id`) REFERENCES `purchases`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL )");
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_inventory_transactions_inventory_item_id` ON `inventory_transactions` (`inventory_item_id`)");
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_inventory_transactions_purchase_id` ON `inventory_transactions` (`purchase_id`)");

            // ---- reminders ----
            db.execSQL("CREATE TABLE IF NOT EXISTS `reminders` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, "
                    + "`invoice_id` INTEGER NOT NULL, `reminder_type` TEXT NOT NULL, `scheduled_date` INTEGER NOT NULL, "
                    + "`notified_at` INTEGER, `is_resolved` INTEGER NOT NULL, `created_at` INTEGER NOT NULL, "
                    + "FOREIGN KEY(`invoice_id`) REFERENCES `invoices`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )");
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_reminders_invoice_id_reminder_type_scheduled_date` "
                    + "ON `reminders` (`invoice_id`, `reminder_type`, `scheduled_date`)");

            // ---- audit_log ----
            db.execSQL("CREATE TABLE IF NOT EXISTS `audit_log` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, "
                    + "`entity_type` TEXT NOT NULL, `entity_id` INTEGER NOT NULL, `action` TEXT NOT NULL, "
                    + "`summary` TEXT NOT NULL, `created_at` INTEGER NOT NULL)");
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_audit_log_entity_type_entity_id` ON `audit_log` (`entity_type`, `entity_id`)");
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_audit_log_created_at` ON `audit_log` (`created_at`)");
        }
    };

    /** v2 -> v3: rental days on quotation and invoice items (existing rows = 1 day, totals unchanged). */
    public static final Migration MIGRATION_2_3 = new Migration(2, 3) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase db) {
            db.execSQL("ALTER TABLE `quotation_items` ADD COLUMN `days` INTEGER NOT NULL DEFAULT 1");
            db.execSQL("ALTER TABLE `invoice_items` ADD COLUMN `days` INTEGER NOT NULL DEFAULT 1");
        }
    };

    public static final Migration[] ALL = new Migration[]{
            MIGRATION_1_2, MIGRATION_2_3
    };
}
