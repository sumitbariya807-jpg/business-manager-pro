package com.businessmanager.data.dao;

import androidx.room.Dao;
import androidx.room.Query;

import com.businessmanager.data.model.CustomerAmount;

import java.util.List;

/**
 * Read-only totals for the dashboard. All dates are epoch days, ranges are inclusive.
 * Revenue is recognised from invoices only (excluding DRAFT and CANCELLED);
 * quotations are never revenue, and payments are cash received, not new revenue.
 */
@Dao
public interface DashboardDao {

    @Query("SELECT COALESCE(SUM(total_paise), 0) FROM invoices "
            + "WHERE status NOT IN ('DRAFT','CANCELLED') AND invoice_date BETWEEN :fromDay AND :toDay")
    long revenue(long fromDay, long toDay);

    @Query("SELECT COALESCE(SUM(amount_paise), 0) FROM payments WHERE payment_date BETWEEN :fromDay AND :toDay")
    long received(long fromDay, long toDay);

    /** Outstanding right now, across all dates. */
    @Query("SELECT COALESCE(SUM(total_paise - amount_paid_paise), 0) FROM invoices "
            + "WHERE status IN ('UNPAID','PARTIALLY_PAID')")
    long pendingNow();

    @Query("SELECT COUNT(*) FROM invoices WHERE status IN ('UNPAID','PARTIALLY_PAID') "
            + "AND total_paise > amount_paid_paise")
    int openInvoiceCount();

    @Query("SELECT COUNT(*) FROM invoices WHERE status IN ('UNPAID','PARTIALLY_PAID') "
            + "AND total_paise > amount_paid_paise AND due_date < :todayDay")
    int overdueCount(long todayDay);

    @Query("SELECT COUNT(*) FROM invoices WHERE status != 'CANCELLED' AND invoice_date BETWEEN :fromDay AND :toDay")
    int invoiceCount(long fromDay, long toDay);

    @Query("SELECT c.id AS customerId, c.name AS name, SUM(i.total_paise) AS amountPaise "
            + "FROM invoices i JOIN customers c ON c.id = i.customer_id "
            + "WHERE i.status NOT IN ('DRAFT','CANCELLED') AND i.invoice_date BETWEEN :fromDay AND :toDay "
            + "GROUP BY c.id ORDER BY amountPaise DESC LIMIT :limit")
    List<CustomerAmount> topCustomers(long fromDay, long toDay, int limit);

    // ------------------------------------------------------------------ reports

    @Query("SELECT COALESCE(SUM(tax_paise), 0) FROM invoices "
            + "WHERE status NOT IN ('DRAFT','CANCELLED') AND invoice_date BETWEEN :fromDay AND :toDay")
    long taxInvoiced(long fromDay, long toDay);

    @Query("SELECT COALESCE(SUM(transport_paise), 0) FROM invoices "
            + "WHERE status NOT IN ('DRAFT','CANCELLED') AND invoice_date BETWEEN :fromDay AND :toDay")
    long transportInvoiced(long fromDay, long toDay);

    /** Invoice lines that look like labour charges (labour / labor / manpower / helper in the item name). */
    @Query("SELECT COALESCE(SUM(ii.amount_paise), 0) FROM invoice_items ii JOIN invoices i ON i.id = ii.invoice_id "
            + "WHERE i.status NOT IN ('DRAFT','CANCELLED') AND i.invoice_date BETWEEN :fromDay AND :toDay "
            + "AND (LOWER(ii.item_name) LIKE '%labour%' OR LOWER(ii.item_name) LIKE '%labor%' "
            + "OR LOWER(ii.item_name) LIKE '%manpower%' OR LOWER(ii.item_name) LIKE '%helper%')")
    long labourInvoiced(long fromDay, long toDay);

    /** Per customer: invoiced and received in the period, and outstanding today. */
    @Query("SELECT * FROM (SELECT c.id AS customerId, c.name AS name, "
            + "COALESCE((SELECT SUM(i.total_paise) FROM invoices i WHERE i.customer_id = c.id "
            + "  AND i.status NOT IN ('DRAFT','CANCELLED') AND i.invoice_date BETWEEN :fromDay AND :toDay), 0) AS invoicedPaise, "
            + "COALESCE((SELECT SUM(p.amount_paise) FROM payments p WHERE p.customer_id = c.id "
            + "  AND p.payment_date BETWEEN :fromDay AND :toDay), 0) AS receivedPaise, "
            + "COALESCE((SELECT SUM(i.total_paise - i.amount_paid_paise) FROM invoices i WHERE i.customer_id = c.id "
            + "  AND i.status IN ('UNPAID','PARTIALLY_PAID')), 0) AS outstandingPaise "
            + "FROM customers c) WHERE invoicedPaise > 0 OR receivedPaise > 0 OR outstandingPaise > 0 "
            + "ORDER BY invoicedPaise DESC, outstandingPaise DESC, name COLLATE NOCASE")
    List<com.businessmanager.data.model.CustomerReportRow> customerReport(long fromDay, long toDay);
}
