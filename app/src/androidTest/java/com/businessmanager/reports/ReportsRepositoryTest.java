package com.businessmanager.reports;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import androidx.room.Room;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.businessmanager.data.DevDataSeeder;
import com.businessmanager.data.database.AppDatabase;
import com.businessmanager.data.model.CategoryTotal;
import com.businessmanager.data.model.CustomerReportRow;
import com.businessmanager.data.repository.RepoResult;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.time.LocalDate;

/**
 * Reports must agree with the dashboard and with themselves (every breakdown adds up to its total).
 * Right-click this file -> Run 'ReportsRepositoryTest'.
 */
@RunWith(AndroidJUnit4.class)
public class ReportsRepositoryTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 11, 16);
    private AppDatabase db;

    @Before
    public void setUp() {
        Context ctx = ApplicationProvider.getApplicationContext();
        db = AppDatabase.configure(Room.inMemoryDatabaseBuilder(ctx, AppDatabase.class)).build();
        RepoResult<?> seeded = DevDataSeeder.seed(db, TODAY);
        assertTrue(seeded.message, seeded.isOk());
    }

    @After
    public void tearDown() {
        db.close();
    }

    @Test
    public void financialYearProfitAndLoss() {
        ReportData d = new ReportsRepository(db).loadSync(ReportPeriods.THIS_FY, TODAY);
        assertEquals("FY 2026-27", d.periodLabel);
        assertEquals(8_615_000, d.revenuePaise);       // same as the dashboard
        assertEquals(880_000, d.expensesPaise);
        assertEquals(930_000, d.totalPurchasesPaise());
        assertEquals(900_000, d.purchaseAssetPaise);    // chairs: not deducted from profit
        assertEquals(7_705_000, d.netProfitPaise());
        assertEquals(3_000_000, d.receivedPaise);
        assertEquals(5_615_000, d.receivableNowPaise);
        assertEquals(d.receivedPaise - d.expensesPaise - d.purchasesPaidPaise, d.netCashPaise());
        assertFalse(d.isEmpty());
        assertEquals(8, d.months.size());               // Apr .. Nov
    }

    @Test
    public void breakdownsAddUp() {
        ReportData d = new ReportsRepository(db).loadSync(ReportPeriods.THIS_FY, TODAY);
        long cat = 0, modes = 0, items = 0, monthsRevenue = 0, invoiced = 0, outstanding = 0;
        for (CategoryTotal t : d.expenseCategories) cat += t.totalPaise;
        for (CategoryTotal t : d.paymentModes) modes += t.totalPaise;
        for (CategoryTotal t : d.itemPurchases) items += t.totalPaise;
        for (ReportData.Month m : d.months) monthsRevenue += m.revenuePaise;
        for (CustomerReportRow r : d.customers) {
            invoiced += r.invoicedPaise;
            outstanding += r.outstandingPaise;
        }
        assertEquals(d.expensesPaise, cat);
        assertEquals(d.receivedPaise, modes);
        assertEquals(d.totalPurchasesPaise(), items);
        assertEquals(d.revenuePaise, monthsRevenue);
        assertEquals(d.revenuePaise, invoiced);
        assertEquals(d.receivableNowPaise, outstanding);
    }

    @Test
    public void exportsBuildWithoutErrors() {
        ReportData d = new ReportsRepository(db).loadSync(ReportPeriods.ALL_TIME, TODAY);
        String csv = ReportExport.toCsv(d);
        assertTrue(csv.contains("PROFIT & LOSS"));
        assertTrue(ReportExport.toDocument(d, db.businessProfileDao().getNow(), false, "16 Nov 2026").tables.size() >= 3);
    }

    @Test
    public void emptyPeriodIsEmpty() {
        ReportData d = new ReportsRepository(db).loadSync(ReportPeriods.LAST_YEAR, TODAY);
        assertEquals(0, d.revenuePaise);
        assertEquals(0, d.expensesPaise);
    }
}
