package com.businessmanager.reports;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.businessmanager.data.entity.BusinessProfile;
import com.businessmanager.data.model.CategoryTotal;
import com.businessmanager.data.model.CustomerReportRow;
import com.businessmanager.pdf.DocumentData;

import org.junit.Test;

import java.time.LocalDate;

public class ReportExportTest {

    /** A small FY: Milan Tower invoiced 36,150; 20,000 received; costs and an asset purchase. */
    static ReportData sample() {
        ReportData d = new ReportData();
        d.periodLabel = "FY 2026-27";
        d.fromDay = LocalDate.of(2026, 4, 1).toEpochDay();
        d.toDay = LocalDate.of(2027, 3, 31).toEpochDay();
        d.revenuePaise = 3_615_000;
        d.expensesPaise = 450_000;
        d.purchaseExpensePaise = 50_000;
        d.purchaseJobPaise = 100_000;
        d.purchaseAssetPaise = 2_000_000;
        d.receivedPaise = 2_000_000;
        d.purchasesPaidPaise = 1_500_000;
        d.receivableNowPaise = 1_615_000;
        d.payableNowPaise = 650_000;
        d.months.add(new ReportData.Month("Nov 26", 3_615_000, 2_000_000, 600_000, 1_950_000));
        CategoryTotal fuel = new CategoryTotal();
        fuel.category = "FUEL";
        fuel.totalPaise = 150_000;
        CategoryTotal labour = new CategoryTotal();
        labour.category = "LABOUR";
        labour.totalPaise = 300_000;
        d.expenseCategories.add(labour);
        d.expenseCategories.add(fuel);
        CustomerReportRow c = new CustomerReportRow();
        c.name = "Milan Tower, Andheri";
        c.invoicedPaise = 3_615_000;
        c.receivedPaise = 2_000_000;
        c.outstandingPaise = 1_615_000;
        d.customers.add(c);
        return d;
    }

    @Test
    public void profitExcludesAssetsCashIncludesThem() {
        ReportData d = sample();
        assertEquals(600_000, d.totalCostsPaise());
        assertEquals(3_015_000, d.netProfitPaise());           // 36,150 - 6,000
        assertEquals(1_950_000, d.cashOutPaise());             // expenses 4,500 + purchases paid 15,000
        assertEquals(50_000, d.netCashPaise());                // 20,000 - 19,500
        assertEquals(8340, d.marginBp());                      // 83.40 %
        assertEquals(2_150_000, d.totalPurchasesPaise());
    }

    @Test
    public void shareOfTotal() {
        assertEquals("33.33%", ReportExport.share(1, 3));
        assertEquals("0%", ReportExport.share(5, 0));
        assertEquals("100%", ReportExport.share(7, 7));
    }

    @Test
    public void csvContainsSectionsAndQuotedNames() {
        String csv = ReportExport.toCsv(sample());
        assertTrue(csv.contains("Net profit,30150.00\r\n"));
        assertTrue(csv.contains("Net cash,500.00\r\n"));
        assertTrue(csv.contains("\"Milan Tower, Andheri\",36150.00,20000.00,16150.00"));
        assertTrue(csv.contains("Labour,3000.00"));
        assertTrue(csv.contains("Nov 26,36150.00,6000.00,30150.00,20000.00,19500.00"));
    }

    @Test
    public void pdfDocumentHasTablesAndNotes() {
        BusinessProfile p = new BusinessProfile();
        p.businessName = "Shree Event Setup";
        DocumentData doc = ReportExport.toDocument(sample(), p, false, "17 Nov 2026");
        assertEquals("BUSINESS REPORT", doc.title);
        assertEquals("Report_FY_2026_27", doc.number);
        assertEquals("Profit & Loss", doc.tables.get(0).title);
        String[] last = doc.tables.get(0).rows.get(doc.tables.get(0).rows.size() - 1);
        assertEquals("Net profit", last[0]);
        assertEquals("Rs. 30,150.00", last[1]);
        assertTrue(doc.sections.get(0).body.contains("Asset"));
    }
}
