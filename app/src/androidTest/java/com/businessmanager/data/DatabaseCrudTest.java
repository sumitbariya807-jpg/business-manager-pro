package com.businessmanager.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import androidx.room.Room;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.businessmanager.data.database.AppDatabase;
import com.businessmanager.data.entity.Customer;
import com.businessmanager.data.entity.InventoryItem;
import com.businessmanager.data.entity.InventoryTxnType;
import com.businessmanager.data.entity.Invoice;
import com.businessmanager.data.entity.InvoiceItem;
import com.businessmanager.data.entity.InvoiceStatus;
import com.businessmanager.data.entity.Payment;
import com.businessmanager.data.entity.PaymentMode;
import com.businessmanager.data.entity.Quotation;
import com.businessmanager.data.entity.QuotationItem;
import com.businessmanager.data.entity.QuotationStatus;
import com.businessmanager.data.entity.ReminderType;
import com.businessmanager.data.model.CustomerSummary;
import com.businessmanager.data.model.DashboardSummary;
import com.businessmanager.data.repository.CustomerRepository;
import com.businessmanager.data.repository.DashboardRepository;
import com.businessmanager.data.repository.InventoryRepository;
import com.businessmanager.data.repository.InvoiceRepository;
import com.businessmanager.data.repository.PaymentRepository;
import com.businessmanager.data.repository.QuotationRepository;
import com.businessmanager.data.repository.ReminderRepository;
import com.businessmanager.data.repository.RepoResult;
import com.businessmanager.utils.DateRangeUtils;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Runs on the emulator/phone against a fresh in-memory database.
 * Right-click this file -> Run 'DatabaseCrudTest'.
 */
@RunWith(AndroidJUnit4.class)
public class DatabaseCrudTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 11, 16);

    private AppDatabase db;
    private CustomerRepository customers;
    private QuotationRepository quotations;
    private InvoiceRepository invoices;
    private PaymentRepository payments;

    @Before
    public void setUp() {
        Context ctx = ApplicationProvider.getApplicationContext();
        db = AppDatabase.configure(Room.inMemoryDatabaseBuilder(ctx, AppDatabase.class)).build();
        customers = new CustomerRepository(db);
        quotations = new QuotationRepository(db);
        invoices = new InvoiceRepository(db);
        payments = new PaymentRepository(db);
    }

    @After
    public void tearDown() {
        db.close();
    }

    @Test
    public void defaultRowsAreCreated() {
        assertNotNull(db.appSettingsDao().getNow());
        assertEquals("INV", db.appSettingsDao().getNow().invoicePrefix);
        assertNotNull(db.businessProfileDao().getNow());
    }

    @Test
    public void customerCrudAndValidation() {
        long id = ok(customers.saveSync(customer("Milan Tower", "98765 43210")));
        Customer c = db.customerDao().getById(id);
        assertEquals("9876543210", c.phone);

        c.notes = "Pays by UPI";
        ok(customers.saveSync(c));
        assertEquals("Pays by UPI", db.customerDao().getById(id).notes);

        assertEquals(RepoResult.Code.VALIDATION, customers.saveSync(customer("", "")).code);
        assertEquals(RepoResult.Code.VALIDATION, customers.saveSync(customer("X", "123")).code);
        assertEquals(RepoResult.Code.CONFLICT, customers.saveSync(customer("Other", "9876543210")).code);

        ok(customers.deleteSync(id));
        assertNull(db.customerDao().getById(id));
    }

    @Test
    public void customerSearchAndArchive() {
        Customer milan = customer("Milan Tower", "9876543210");
        milan.companyName = "Milan Tower Society";
        long a = ok(customers.saveSync(milan));
        ok(customers.saveSync(customer("Rahul Patel", "9123456780")));

        assertEquals(2, customers.searchSync("", false).size());
        assertEquals(1, customers.searchSync("milan", false).size());   // name, case-insensitive
        assertEquals(1, customers.searchSync("91234", false).size());   // phone
        assertEquals(1, customers.searchSync("Society", false).size()); // building / company
        assertEquals(0, customers.searchSync("xyz", false).size());

        ok(customers.setArchivedSync(a, true));
        assertEquals(1, customers.searchSync("", false).size());        // hidden by default
        List<CustomerSummary> all = customers.searchSync("", true);
        assertEquals(2, all.size());
        assertTrue(all.get(1).isArchived);                              // archived listed last
        ok(customers.setArchivedSync(a, false));
        assertEquals(2, customers.searchSync("", false).size());
    }

    @Test
    public void milanTowerQuotationTotalsAndConversion() {
        long cust = ok(customers.saveSync(customer("Milan Tower", "9876543210")));
        long qid = ok(quotations.saveSync(milanQuotation(cust), milanItems(false)));

        Quotation q = db.quotationDao().getById(qid);
        assertEquals("QT-2026-001", q.quotationNumber);
        assertEquals(3_615_000, q.grandTotalPaise);          // Rs. 36,150
        assertEquals(1_500_000, q.optionalUnselectedPaise);  // Rs. 15,000 upgrade, NOT in total
        assertEquals(10, db.quotationDao().getItems(qid).size());

        long invId = ok(quotations.convertToInvoiceSync(qid, TODAY, TODAY.plusDays(15)));
        Invoice inv = db.invoiceDao().getById(invId);
        assertEquals("INV-2026-001", inv.invoiceNumber);
        assertEquals(3_615_000, inv.totalPaise);
        assertEquals(9, db.invoiceDao().getItems(invId).size()); // unselected upgrade left out
        assertEquals(QuotationStatus.ACCEPTED, db.quotationDao().getById(qid).status);

        // Never twice, never deleted, never edited after conversion
        assertEquals(RepoResult.Code.CONFLICT, quotations.convertToInvoiceSync(qid, TODAY, TODAY).code);
        assertEquals(RepoResult.Code.CONFLICT, quotations.deleteSync(qid).code);
        assertEquals(RepoResult.Code.CONFLICT, quotations.saveSync(db.quotationDao().getById(qid), milanItems(true)).code);
        assertEquals(1, db.dashboardDao().invoiceCount(0, Long.MAX_VALUE));
    }

    @Test
    public void optionalUpgradeSelectedIsIncluded() {
        long cust = ok(customers.saveSync(customer("Milan Tower", "9876543210")));
        long qid = ok(quotations.saveSync(milanQuotation(cust), milanItems(true)));
        assertEquals(5_115_000, db.quotationDao().getById(qid).grandTotalPaise); // Rs. 51,150
        long invId = ok(quotations.convertToInvoiceSync(qid, TODAY, TODAY));
        assertEquals(5_115_000, db.invoiceDao().getById(invId).totalPaise);
    }

    @Test
    public void toggleOptionalUpgradeRecalculatesTotal() {
        long cust = ok(customers.saveSync(customer("Milan Tower", "9876543210")));
        long qid = ok(quotations.saveSync(milanQuotation(cust), milanItems(false)));
        long upgradeId = 0;
        for (QuotationItem it : db.quotationDao().getItems(qid)) if (it.isOptional) upgradeId = it.id;
        ok(quotations.setOptionalSelectedSync(qid, upgradeId, true));
        assertEquals(5_115_000, db.quotationDao().getById(qid).grandTotalPaise);
        assertEquals(0, db.quotationDao().getById(qid).optionalUnselectedPaise);
        // Item ids change when items are re-saved, so look the upgrade up again.
        for (QuotationItem it : db.quotationDao().getItems(qid)) if (it.isOptional) upgradeId = it.id;
        ok(quotations.setOptionalSelectedSync(qid, upgradeId, false));
        assertEquals(3_615_000, db.quotationDao().getById(qid).grandTotalPaise);
        assertEquals("QT-2026-001", db.quotationDao().getById(qid).quotationNumber); // number never changes
    }

    @Test
    public void duplicateQuotationGetsNewNumber() {
        long cust = ok(customers.saveSync(customer("Milan Tower", "9876543210")));
        long qid = ok(quotations.saveSync(milanQuotation(cust), milanItems(false)));
        long copy = ok(quotations.duplicateSync(qid));
        Quotation c = db.quotationDao().getById(copy);
        assertFalse(c.quotationNumber.equals(db.quotationDao().getById(qid).quotationNumber));
        assertEquals(3_615_000, c.grandTotalPaise);
        assertEquals(QuotationStatus.PENDING, c.status);
    }

    /** The Rs. 50,000 example from the brief: 20,000 + 10,000 paid -> 20,000 remaining. */
    @Test
    public void partialPaymentsAndDuplicatePrevention() {
        long cust = ok(customers.saveSync(customer("Milan Tower", "9876543210")));
        long invId = ok(invoices.createSync(invoice(cust),
                Collections.singletonList(invItem("Event setup", 1_000, 5_000_000))));
        assertEquals(InvoiceStatus.UNPAID, db.invoiceDao().getById(invId).status);

        ok(payments.recordSync(payment(cust, invId, TODAY.minusDays(5), 2_000_000), false));
        assertEquals(InvoiceStatus.PARTIALLY_PAID, db.invoiceDao().getById(invId).status);

        long second = ok(payments.recordSync(payment(cust, invId, TODAY.minusDays(1), 1_000_000), false));
        Invoice inv = db.invoiceDao().getById(invId);
        assertEquals(2_000_000, inv.balancePaise());
        assertEquals("RCPT-2026-002", db.paymentDao().getById(second).receiptNumber);

        // Same customer, date and amount again -> flagged, nothing saved
        RepoResult<Long> dup = payments.recordSync(payment(cust, invId, TODAY.minusDays(1), 1_000_000), false);
        assertEquals(RepoResult.Code.POSSIBLE_DUPLICATE, dup.code);
        assertEquals(2, db.paymentDao().countForInvoice(invId));

        // More than the balance -> refused
        assertEquals(RepoResult.Code.VALIDATION,
                payments.recordSync(payment(cust, invId, TODAY, 2_500_000), false).code);

        ok(payments.recordSync(payment(cust, invId, TODAY, 2_000_000), false));
        assertEquals(InvoiceStatus.PAID, db.invoiceDao().getById(invId).status);

        // Cannot cancel while payments exist; deleting a payment re-opens the invoice
        assertEquals(RepoResult.Code.CONFLICT, invoices.cancelSync(invId, "test").code);
        ok(payments.deleteSync(second));
        inv = db.invoiceDao().getById(invId);
        assertEquals(InvoiceStatus.PARTIALLY_PAID, inv.status);
        assertEquals(1_000_000, inv.balancePaise());

        CustomerSummary s = db.customerDao().getSummary(cust);
        assertEquals(5_000_000, s.totalInvoicedPaise);
        assertEquals(4_000_000, s.totalReceivedPaise);
        assertEquals(1_000_000, s.outstandingPaise);
    }

    @Test
    public void customerWithInvoiceCannotBeDeleted() {
        long cust = ok(customers.saveSync(customer("Milan Tower", "9876543210")));
        ok(invoices.createSync(invoice(cust), Collections.singletonList(invItem("Chairs", 50_000, 1_500))));
        assertEquals(RepoResult.Code.CONFLICT, customers.deleteSync(cust).code);
        assertNotNull(db.customerDao().getById(cust));
    }

    @Test
    public void reminderIsNeverDuplicated() {
        long cust = ok(customers.saveSync(customer("Milan Tower", "9876543210")));
        long invId = ok(invoices.createSync(invoice(cust), Collections.singletonList(invItem("Fans", 5_000, 20_000))));
        ReminderRepository reminders = new ReminderRepository(db);
        long day = TODAY.toEpochDay();
        assertTrue(reminders.createIfNewSync(invId, ReminderType.DUE_TODAY, day) > 0);
        assertEquals(-1, reminders.createIfNewSync(invId, ReminderType.DUE_TODAY, day));
        assertFalse(reminders.isResolvedSync(invId));
        ok(reminders.resolveSync(invId));
        assertTrue(reminders.isResolvedSync(invId));
    }

    /** Loads the sample data and checks every dashboard number against hand-calculated values. */
    @Test
    public void dashboardTotalsFromSampleData() {
        ok(DevDataSeeder.seed(db, TODAY));
        DashboardRepository dash = new DashboardRepository(db);

        DashboardSummary fy = dash.calculateSync(DateRangeUtils.thisFinancialYear(TODAY), TODAY);
        assertEquals(8_615_000, fy.totalRevenuePaise);      // 36,150 + 50,000
        assertEquals(3_000_000, fy.paymentsReceivedPaise);  // 20,000 + 10,000
        assertEquals(5_615_000, fy.pendingPaymentsPaise);   // 6,150 + 50,000
        assertEquals(880_000, fy.totalExpensesPaise);       // 1,800 + 4,500 + 2,500
        assertEquals(930_000, fy.totalPurchasesPaise);      // chairs 9,000 (asset) + ties 300
        assertEquals(7_705_000, fy.netPaise);               // 86,150 - 8,800 - 300 (asset excluded)
        assertEquals(2, fy.pendingInvoices);
        assertEquals(1, fy.overduePayments);
        assertEquals(1, fy.quotationsThisMonth);            // Milan quote is dated 31 Oct
        assertEquals(1, fy.invoicesThisMonth);
        assertEquals(2, fy.recentPayments.size());
        assertEquals(6, fy.monthly.size());

        DashboardSummary month = dash.calculateSync(DateRangeUtils.thisMonth(TODAY), TODAY);
        assertEquals(3_615_000, month.totalRevenuePaise);
        assertEquals(2_705_000, month.netPaise);            // 36,150 - 8,800 - 300

        // Loading twice is refused
        assertEquals(RepoResult.Code.CONFLICT, DevDataSeeder.seed(db, TODAY).code);
        assertTrue(db.auditLogDao().count() > 0);
    }

    @Test
    public void inventoryStockRules() {
        ok(DevDataSeeder.seed(db, TODAY));
        InventoryItem chairs = db.inventoryDao().findByName("Plastic chairs");
        assertEquals(120_000, chairs.totalQtyMilli);       // 100 opening + 20 purchased
        InventoryRepository inv = new InventoryRepository(db);
        assertEquals(RepoResult.Code.VALIDATION,
                inv.moveStockSync(chairs.id, InventoryTxnType.RENT_OUT, 130_000, TODAY.toEpochDay(), null).code);
        ok(inv.moveStockSync(chairs.id, InventoryTxnType.RENT_OUT, 50_000, TODAY.toEpochDay(), "Wedding"));
        chairs = db.inventoryDao().getItem(chairs.id);
        assertEquals(70_000, chairs.availableQtyMilli);
        assertEquals(50_000, chairs.rentedQtyMilli);
    }

    @Test
    public void deleteAllBusinessRecordsKeepsSettings() {
        ok(DevDataSeeder.seed(db, TODAY));
        DevDataSeeder.deleteAllBusinessRecords(db);
        assertEquals(0, db.customerDao().count());
        assertNotNull(db.appSettingsDao().getNow());
        assertNotNull(db.businessProfileDao().getNow());
    }

    // ------------------------------------------------------------------ helpers

    private static <T> T ok(RepoResult<T> r) {
        assertTrue("Expected OK but got " + r.code + ": " + r.message, r.isOk());
        return r.data;
    }

    private static Customer customer(String name, String phone) {
        Customer c = new Customer();
        c.name = name;
        c.phone = phone;
        return c;
    }

    private static Quotation milanQuotation(long customerId) {
        Quotation q = new Quotation();
        q.customerId = customerId;
        q.quotationDate = LocalDate.of(2026, 10, 31).toEpochDay();
        q.projectName = "Milan Tower setup";
        return q;
    }

    private static List<QuotationItem> milanItems(boolean upgradeSelected) {
        List<QuotationItem> items = new ArrayList<>(Arrays.asList(
                qItem("Kitchen setup (20 x 25)", 500_000, 1_000),
                qItem("Fans", 5_000, 20_000),
                qItem("Chairs", 50_000, 1_500),
                qItem("Coolers", 4_000, 200_000),
                qItem("LED Lights", 15_000, 20_000),
                qItem("Carpet", 2_000_000, 400),
                qItem("Tables", 12_000, 20_000),
                qItem("Ceiling Lighting", 20_000, 25_000),
                qItem("Transport (both ways)", 1_000, 300_000)));
        QuotationItem up = qItem("Circular-type lighting", 1_000, 1_500_000);
        up.isOptional = true;
        up.isSelected = upgradeSelected;
        items.add(up);
        return items;
    }

    private static QuotationItem qItem(String name, long qty, long rate) {
        QuotationItem it = new QuotationItem();
        it.itemName = name;
        it.quantityMilli = qty;
        it.ratePaise = rate;
        return it;
    }

    private static InvoiceItem invItem(String name, long qty, long rate) {
        InvoiceItem it = new InvoiceItem();
        it.itemName = name;
        it.quantityMilli = qty;
        it.ratePaise = rate;
        return it;
    }

    private static Invoice invoice(long customerId) {
        Invoice inv = new Invoice();
        inv.customerId = customerId;
        inv.invoiceDate = TODAY.minusDays(10).toEpochDay();
        inv.dueDate = TODAY.plusDays(5).toEpochDay();
        return inv;
    }

    private static Payment payment(long customerId, long invoiceId, LocalDate date, long amount) {
        Payment p = new Payment();
        p.customerId = customerId;
        p.invoiceId = invoiceId;
        p.paymentDate = date.toEpochDay();
        p.amountPaise = amount;
        p.mode = PaymentMode.UPI;
        return p;
    }
}
