package com.businessmanager.reports;

import com.businessmanager.data.entity.BusinessProfile;
import com.businessmanager.data.model.CategoryTotal;
import com.businessmanager.data.model.CustomerReportRow;
import com.businessmanager.pdf.DocumentData;
import com.businessmanager.pdf.DocumentDataFactory;
import com.businessmanager.utils.CsvWriter;
import com.businessmanager.utils.Formatters;
import com.businessmanager.utils.MoneyUtils;
import com.businessmanager.utils.QuantityUtils;

import java.util.List;

/** Turns a ReportData into a printable PDF document or a CSV file. Pure Java (unit-tested). */
public final class ReportExport {

    public static final String ASSUMPTIONS =
            "Profit & Loss (accrual): revenue = invoices issued in the period (drafts and cancelled invoices excluded), "
                    + "including any GST charged. Quotations are never revenue. Costs = expenses + purchases marked "
                    + "Expense or Job material. Purchases marked Asset (equipment you keep) are money spent but are not "
                    + "deducted from profit.\n"
                    + "Cash flow: money in = payments received in the period; money out = expenses + amounts paid for "
                    + "purchases in the period (supplier payments are counted on the purchase date).\n"
                    + "Receivable and payable are today's balances, not limited to the period. Labour charged is taken from "
                    + "invoice lines whose name contains labour / labor / manpower / helper. Transport cost = Transportation "
                    + "and Fuel expenses.";

    private static final float[] TWO = {3f, 1.4f};
    private static final boolean[] RIGHT2 = {false, true};

    private ReportExport() {
    }

    public static String fileStem(ReportData d) {
        return "Report_" + d.periodLabel.replaceAll("[^A-Za-z0-9]+", "_").replaceAll("_+$", "");
    }

    // ------------------------------------------------------------------ PDF

    public static DocumentData toDocument(ReportData d, BusinessProfile profile, boolean hasLogo, String generatedOn) {
        DocumentData doc = new DocumentData();
        doc.title = "BUSINESS REPORT";
        doc.number = fileStem(d);
        doc.meta.add(new DocumentData.Pair("Period", d.periodLabel));
        doc.meta.add(new DocumentData.Pair("From", Formatters.date(d.fromDay)));
        doc.meta.add(new DocumentData.Pair("To", Formatters.date(d.toDay)));
        doc.meta.add(new DocumentData.Pair("Generated", generatedOn));
        DocumentDataFactory.business(doc, profile, hasLogo);

        DocumentData.Table pl = new DocumentData.Table("Profit & Loss", new String[]{"", "Amount"}, TWO, RIGHT2);
        pl.row("Revenue (invoices issued)", MoneyUtils.format(d.revenuePaise));
        if (d.taxPaise > 0) pl.row("   of which GST charged", MoneyUtils.format(d.taxPaise));
        pl.row("Less: expenses", "- " + MoneyUtils.format(d.expensesPaise));
        pl.row("Less: purchases (expense)", "- " + MoneyUtils.format(d.purchaseExpensePaise));
        pl.row("Less: purchases (job material)", "- " + MoneyUtils.format(d.purchaseJobPaise));
        pl.row(d.netProfitPaise() >= 0 ? "Net profit" : "Net loss", MoneyUtils.format(Math.abs(d.netProfitPaise())));
        pl.boldLastRow = true;
        doc.tables.add(pl);

        DocumentData.Table cash = new DocumentData.Table("Cash flow", new String[]{"", "Amount"}, TWO, RIGHT2);
        cash.row("Money received from customers", MoneyUtils.format(d.receivedPaise));
        cash.row("Paid for expenses", "- " + MoneyUtils.format(d.expensesPaise));
        cash.row("Paid for purchases", "- " + MoneyUtils.format(d.purchasesPaidPaise));
        cash.row(d.netCashPaise() >= 0 ? "Net cash in" : "Net cash out", MoneyUtils.format(Math.abs(d.netCashPaise())));
        cash.boldLastRow = true;
        doc.tables.add(cash);

        DocumentData.Table pos = new DocumentData.Table("Other figures", new String[]{"", "Amount"}, TWO, RIGHT2);
        pos.row("Equipment bought (assets, not in profit)", MoneyUtils.format(d.purchaseAssetPaise));
        pos.row("Customers owe you today", MoneyUtils.format(d.receivableNowPaise));
        pos.row("You owe suppliers today", MoneyUtils.format(d.payableNowPaise));
        pos.row("Transport charged to customers", MoneyUtils.format(d.transportChargedPaise));
        pos.row("Transport & fuel costs", MoneyUtils.format(d.transportCostPaise));
        pos.row("Labour charged to customers", MoneyUtils.format(d.labourChargedPaise));
        pos.row("Labour paid", MoneyUtils.format(d.labourCostPaise));
        doc.tables.add(pos);

        List<ReportData.Month> active = new java.util.ArrayList<>();
        for (ReportData.Month x : d.months) {
            if (x.revenuePaise != 0 || x.costsPaise != 0 || x.receivedPaise != 0) active.add(x);
        }
        if (!active.isEmpty()) {
            DocumentData.Table m = new DocumentData.Table("Month by month",
                    new String[]{"Month", "Revenue", "Costs", "Profit", "Received"},
                    new float[]{1.2f, 1.3f, 1.3f, 1.3f, 1.3f}, new boolean[]{false, true, true, true, true});
            long rev = 0, cost = 0, rec = 0;
            for (ReportData.Month x : active) {
                m.row(x.label, MoneyUtils.format(x.revenuePaise), MoneyUtils.format(x.costsPaise),
                        MoneyUtils.format(x.profitPaise()), MoneyUtils.format(x.receivedPaise));
                rev += x.revenuePaise;
                cost += x.costsPaise;
                rec += x.receivedPaise;
            }
            if (active.size() > 1) {
                m.row("Total", MoneyUtils.format(rev), MoneyUtils.format(cost), MoneyUtils.format(rev - cost), MoneyUtils.format(rec));
                m.boldLastRow = true;
            }
            doc.tables.add(m);
        }
        addCategoryTable(doc, "Expenses by category", "Category", d.expenseCategories, true);
        addCategoryTable(doc, "Payments received by mode", "Mode", d.paymentModes, true);
        if (!d.customers.isEmpty()) {
            DocumentData.Table c = new DocumentData.Table("Customers",
                    new String[]{"Customer", "Invoiced", "Received", "Outstanding"},
                    new float[]{2.2f, 1.3f, 1.3f, 1.3f}, new boolean[]{false, true, true, true});
            for (CustomerReportRow r : d.customers) {
                c.row(r.name, MoneyUtils.format(r.invoicedPaise), MoneyUtils.format(r.receivedPaise),
                        MoneyUtils.format(r.outstandingPaise));
            }
            doc.tables.add(c);
        }
        addCategoryTable(doc, "Purchases by item", "Item", d.itemPurchases, false);
        doc.sections.add(new DocumentData.Section("How these numbers are calculated", ASSUMPTIONS));
        return doc;
    }

    private static void addCategoryTable(DocumentData doc, String title, String col, List<CategoryTotal> rows, boolean enumNames) {
        if (rows.isEmpty()) return;
        long total = 0;
        for (CategoryTotal t : rows) total += t.totalPaise;
        DocumentData.Table t = new DocumentData.Table(title, new String[]{col, "Share", "Amount"},
                new float[]{2.6f, 0.8f, 1.4f}, new boolean[]{false, true, true});
        for (CategoryTotal r : rows) {
            t.row(enumNames ? Formatters.enumLabel(r.category) : r.category, share(r.totalPaise, total), MoneyUtils.format(r.totalPaise));
        }
        t.row("Total", "100%", MoneyUtils.format(total));
        t.boldLastRow = true;
        doc.tables.add(t);
    }

    /** 1/3 -> "33.3%" */
    static String share(long part, long total) {
        if (total <= 0) return "0%";
        int bp = (int) Math.round(part * 10000.0 / total);
        return QuantityUtils.formatPercentBp(bp) + "%";
    }

    // ------------------------------------------------------------------ CSV

    public static String toCsv(ReportData d) {
        CsvWriter w = new CsvWriter();
        w.row("Business report", d.periodLabel);
        w.row("From", Formatters.date(d.fromDay), "To", Formatters.date(d.toDay));
        w.row("Amounts in Rs.");
        w.blank();
        w.row("PROFIT & LOSS", "Amount");
        w.row("Revenue (invoices issued)", CsvWriter.money(d.revenuePaise));
        w.row("GST included in revenue", CsvWriter.money(d.taxPaise));
        w.row("Expenses", CsvWriter.money(d.expensesPaise));
        w.row("Purchases - expense", CsvWriter.money(d.purchaseExpensePaise));
        w.row("Purchases - job material", CsvWriter.money(d.purchaseJobPaise));
        w.row("Net profit", CsvWriter.money(d.netProfitPaise()));
        w.blank();
        w.row("CASH FLOW", "Amount");
        w.row("Received from customers", CsvWriter.money(d.receivedPaise));
        w.row("Paid for expenses", CsvWriter.money(d.expensesPaise));
        w.row("Paid for purchases", CsvWriter.money(d.purchasesPaidPaise));
        w.row("Net cash", CsvWriter.money(d.netCashPaise()));
        w.blank();
        w.row("OTHER", "Amount");
        w.row("Equipment bought (assets)", CsvWriter.money(d.purchaseAssetPaise));
        w.row("Receivable today", CsvWriter.money(d.receivableNowPaise));
        w.row("Payable today", CsvWriter.money(d.payableNowPaise));
        w.row("Transport charged", CsvWriter.money(d.transportChargedPaise));
        w.row("Transport and fuel costs", CsvWriter.money(d.transportCostPaise));
        w.row("Labour charged", CsvWriter.money(d.labourChargedPaise));
        w.row("Labour paid", CsvWriter.money(d.labourCostPaise));
        w.blank();
        w.row("MONTH", "Revenue", "Costs", "Profit", "Received", "Cash out");
        for (ReportData.Month m : d.months) {
            w.row(m.label, CsvWriter.money(m.revenuePaise), CsvWriter.money(m.costsPaise), CsvWriter.money(m.profitPaise()),
                    CsvWriter.money(m.receivedPaise), CsvWriter.money(m.cashOutPaise));
        }
        csvCategories(w, "EXPENSE CATEGORY", d.expenseCategories, true);
        csvCategories(w, "PAYMENT MODE", d.paymentModes, true);
        w.blank();
        w.row("CUSTOMER", "Invoiced", "Received", "Outstanding today");
        for (CustomerReportRow r : d.customers) {
            w.row(r.name, CsvWriter.money(r.invoicedPaise), CsvWriter.money(r.receivedPaise), CsvWriter.money(r.outstandingPaise));
        }
        csvCategories(w, "PURCHASED ITEM", d.itemPurchases, false);
        w.blank();
        w.row("Notes", ASSUMPTIONS.replace('\n', ' '));
        return w.toString();
    }

    private static void csvCategories(CsvWriter w, String header, List<CategoryTotal> rows, boolean enumNames) {
        w.blank();
        w.row(header, "Amount");
        for (CategoryTotal t : rows) w.row(enumNames ? Formatters.enumLabel(t.category) : t.category, CsvWriter.money(t.totalPaise));
    }
}
