package com.businessmanager.data;

import androidx.annotation.WorkerThread;

import com.businessmanager.data.database.AppDatabase;
import com.businessmanager.data.entity.AccountingType;
import com.businessmanager.data.entity.Customer;
import com.businessmanager.data.entity.Expense;
import com.businessmanager.data.entity.ExpenseCategory;
import com.businessmanager.data.entity.InventoryItem;
import com.businessmanager.data.entity.Invoice;
import com.businessmanager.data.entity.InvoiceItem;
import com.businessmanager.data.entity.Payment;
import com.businessmanager.data.entity.PaymentMode;
import com.businessmanager.data.entity.PurchaseCategory;
import com.businessmanager.data.entity.Purchase;
import com.businessmanager.data.entity.Quotation;
import com.businessmanager.data.entity.QuotationItem;
import com.businessmanager.data.entity.Supplier;
import com.businessmanager.data.entity.TransportType;
import com.businessmanager.data.repository.CustomerRepository;
import com.businessmanager.data.repository.ExpenseRepository;
import com.businessmanager.data.repository.InventoryRepository;
import com.businessmanager.data.repository.InvoiceRepository;
import com.businessmanager.data.repository.PaymentRepository;
import com.businessmanager.data.repository.PurchaseRepository;
import com.businessmanager.data.repository.QuotationRepository;
import com.businessmanager.data.repository.RepoResult;
import com.businessmanager.data.repository.SupplierRepository;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * DEVELOPMENT ONLY. Loads clearly-labelled sample records so every screen can be tested.
 * Reachable only in debug builds (long-press the dashboard title), and it refuses to run
 * when customers already exist, so it can never mix into real business data.
 *
 * All records go through the real repositories, so this also exercises the business rules.
 */
public final class DevDataSeeder {

    private DevDataSeeder() {
    }

    /** Loads everything in ONE transaction: if any step fails, nothing is saved. */
    @WorkerThread
    public static RepoResult<String> seed(AppDatabase db, LocalDate today) {
        if (db.customerDao().count() > 0) {
            return RepoResult.error(RepoResult.Code.CONFLICT,
                    "Customers already exist. Sample data is only loaded into an empty database.");
        }
        try {
            return RepoResult.ok(db.runInTransaction(() -> seedInTx(db, today)));
        } catch (RuntimeException e) {
            return RepoResult.error(RepoResult.Code.ERROR, e.getMessage());
        }
    }

    private static String seedInTx(AppDatabase db, LocalDate today) {
        CustomerRepository customers = new CustomerRepository(db);
        QuotationRepository quotations = new QuotationRepository(db);
        InvoiceRepository invoices = new InvoiceRepository(db);
        PaymentRepository payments = new PaymentRepository(db);
        ExpenseRepository expenses = new ExpenseRepository(db);
        SupplierRepository suppliers = new SupplierRepository(db);
        PurchaseRepository purchases = new PurchaseRepository(db);
        InventoryRepository inventory = new InventoryRepository(db);

        long milan = check(customers.saveSync(customer("Milan Tower (SAMPLE)", "9876500001", "Milan Tower")));
        long ganesh = check(customers.saveSync(customer("Shree Ganesh Mandal (SAMPLE)", "9876500002", null)));
        long patel = check(customers.saveSync(customer("Rahul Patel (SAMPLE)", "9876500003", null)));

        // 1) The Milan Tower quotation from the project brief: Rs. 36,150 + optional Rs. 15,000 upgrade.
        Quotation q = new Quotation();
        q.customerId = milan;
        q.quotationDate = today.minusDays(16).toEpochDay();
        q.validUntil = today.minusDays(1).toEpochDay();
        q.projectName = "Kitchen and dining setup";
        q.eventLocation = "Milan Tower";
        List<QuotationItem> items = new ArrayList<>(Arrays.asList(
                item("Kitchen setup (20 x 25)", 500_000, "sq. ft.", 1_000),
                item("Fans", 5_000, "pcs", 20_000),
                item("Chairs", 50_000, "pcs", 1_500),
                item("Coolers", 4_000, "pcs", 200_000),
                item("LED Lights", 15_000, "pcs", 20_000),
                item("Carpet", 2_000_000, "sq. ft.", 400),
                item("Tables", 12_000, "pcs", 20_000),
                item("Ceiling Lighting", 20_000, "series", 25_000),
                item("Transport (both ways)", 1_000, "lot", 300_000)));
        QuotationItem upgrade = item("Circular-type lighting", 1_000, "lot", 1_500_000);
        upgrade.isOptional = true;
        upgrade.isSelected = false;
        items.add(upgrade);
        long milanQuote = check(quotations.saveSync(q, items));

        // Convert it: invoice Rs. 36,150, two partial payments, Rs. 6,150 remaining.
        long milanInvoice = check(quotations.convertToInvoiceSync(milanQuote, today.minusDays(10), today.plusDays(5)));
        check(payments.recordSync(payment(milan, milanInvoice, today.minusDays(8), 2_000_000, PaymentMode.UPI, "UPI-SAMPLE-1"), true));
        check(payments.recordSync(payment(milan, milanInvoice, today.minusDays(2), 1_000_000, PaymentMode.CASH, null), true));

        // 2) Overdue invoice: Rs. 50,000, nothing paid, due 25 days ago.
        Invoice ganeshInv = new Invoice();
        ganeshInv.customerId = ganesh;
        ganeshInv.invoiceDate = today.minusDays(40).toEpochDay();
        ganeshInv.dueDate = today.minusDays(25).toEpochDay();
        ganeshInv.projectName = "Ganpati pandal decoration";
        ganeshInv.transportType = TransportType.ONE_WAY;
        ganeshInv.transportPaise = 200_000;
        check(invoices.createSync(ganeshInv, Arrays.asList(
                invItem("Pandal structure", 1_000, "lot", 3_500_000),
                invItem("Decoration lighting", 1_000, "lot", 1_300_000))));

        // 3) A pending quotation for a wedding.
        Quotation wedding = new Quotation();
        wedding.customerId = patel;
        wedding.quotationDate = today.minusDays(3).toEpochDay();
        wedding.validUntil = today.plusDays(12).toEpochDay();
        wedding.projectName = "Wedding mandap";
        wedding.discountPaise = 100_000;
        check(quotations.saveSync(wedding, new ArrayList<>(Arrays.asList(
                item("Mandap with flower decoration", 1_000, "lot", 4_500_000),
                item("Chairs", 200_000, "pcs", 1_500)))));

        // Expenses
        check(expenses.saveSync(expense("Diesel for tempo", ExpenseCategory.FUEL, 180_000, today.minusDays(9))));
        check(expenses.saveSync(expense("Labour - Milan Tower setup", ExpenseCategory.LABOUR, 450_000, today.minusDays(10))));
        check(expenses.saveSync(expense("Tempo hire", ExpenseCategory.TRANSPORTATION, 250_000, today.minusDays(4))));

        // Supplier, inventory and purchases (one ASSET into inventory, one EXPENSE consumable)
        Supplier s = new Supplier();
        s.name = "Sai Furniture & Electricals (SAMPLE)";
        s.phone = "9876500010";
        long supplier = check(suppliers.saveSync(s));
        InventoryItem chairs = new InventoryItem();
        chairs.name = "Plastic chairs";
        chairs.category = PurchaseCategory.CHAIRS;
        chairs.totalQtyMilli = 100_000;
        chairs.purchasePricePaise = 45_000;
        chairs.rentalRatePaise = 1_500;
        long chairsId = check(inventory.saveItemSync(chairs));

        Purchase buyChairs = purchase("Plastic chairs", PurchaseCategory.CHAIRS, 20_000, 45_000,
                AccountingType.ASSET, today.minusDays(6), supplier);
        buyChairs.inventoryItemId = chairsId;
        buyChairs.amountPaidPaise = 500_000; // Rs. 5,000 of Rs. 9,000 paid
        check(purchases.saveSync(buyChairs));
        Purchase ties = purchase("Cable ties and tape", PurchaseCategory.ELECTRICAL_MATERIALS, 1_000, 30_000,
                AccountingType.EXPENSE, today.minusDays(5), supplier);
        ties.amountPaidPaise = 30_000;
        check(purchases.saveSync(ties));

        return "Sample data loaded: 3 customers, 2 quotations, 2 invoices, 2 payments, "
                + "3 expenses, 2 purchases, 1 inventory item.";
    }

    /** Deletes ALL business records (keeps settings and business profile). Debug builds only. */
    @WorkerThread
    public static void deleteAllBusinessRecords(AppDatabase db) {
        db.runInTransaction(() -> {
            String[] tables = {"reminders", "payments", "invoice_items", "invoices", "quotation_items",
                    "quotations", "inventory_transactions", "purchases", "inventory_items", "expenses",
                    "suppliers", "customers", "audit_log"};
            for (String t : tables) {
                db.getOpenHelper().getWritableDatabase().execSQL("DELETE FROM `" + t + "`");
            }
        });
    }

    // ------------------------------------------------------------------ builders

    private static <T> T check(RepoResult<T> r) {
        if (!r.isOk()) {
            throw new IllegalStateException("Sample data failed: " + r.message);
        }
        return r.data;
    }

    private static Customer customer(String name, String phone, String company) {
        Customer c = new Customer();
        c.name = name;
        c.phone = phone;
        c.companyName = company;
        return c;
    }

    private static QuotationItem item(String name, long qtyMilli, String unit, long ratePaise) {
        QuotationItem it = new QuotationItem();
        it.itemName = name;
        it.quantityMilli = qtyMilli;
        it.unit = unit;
        it.ratePaise = ratePaise;
        return it;
    }

    private static InvoiceItem invItem(String name, long qtyMilli, String unit, long ratePaise) {
        InvoiceItem it = new InvoiceItem();
        it.itemName = name;
        it.quantityMilli = qtyMilli;
        it.unit = unit;
        it.ratePaise = ratePaise;
        return it;
    }

    private static Payment payment(long customerId, long invoiceId, LocalDate date, long amount,
                                   PaymentMode mode, String ref) {
        Payment p = new Payment();
        p.customerId = customerId;
        p.invoiceId = invoiceId;
        p.paymentDate = date.toEpochDay();
        p.amountPaise = amount;
        p.mode = mode;
        p.transactionReference = ref;
        return p;
    }

    private static Expense expense(String title, ExpenseCategory cat, long amount, LocalDate date) {
        Expense e = new Expense();
        e.title = title;
        e.category = cat;
        e.amountPaise = amount;
        e.expenseDate = date.toEpochDay();
        e.paymentMode = PaymentMode.CASH;
        return e;
    }

    private static Purchase purchase(String name, PurchaseCategory cat, long qtyMilli, long rate,
                                     AccountingType type, LocalDate date, long supplierId) {
        Purchase p = new Purchase();
        p.itemName = name;
        p.category = cat;
        p.quantityMilli = qtyMilli;
        p.ratePaise = rate;
        p.accountingType = type;
        p.purchaseDate = date.toEpochDay();
        p.supplierId = supplierId;
        return p;
    }
}
