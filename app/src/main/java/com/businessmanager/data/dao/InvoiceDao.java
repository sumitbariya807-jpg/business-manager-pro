package com.businessmanager.data.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Transaction;
import androidx.room.Update;

import com.businessmanager.data.entity.Invoice;
import com.businessmanager.data.entity.InvoiceItem;
import com.businessmanager.data.model.CustomerAmount;
import com.businessmanager.data.model.InvoiceListItem;
import com.businessmanager.data.model.InvoiceWithItems;

import java.util.List;

@Dao
public interface InvoiceDao {

    String LIST_COLUMNS = "i.id AS id, i.invoice_number AS invoiceNumber, i.customer_id AS customerId, "
            + "c.name AS customerName, i.invoice_date AS invoiceDate, i.due_date AS dueDate, "
            + "i.status AS status, i.total_paise AS totalPaise, i.amount_paid_paise AS amountPaidPaise ";

    @Insert
    long insert(Invoice invoice);

    @Update
    int update(Invoice invoice);

    /** Fails with SQLiteConstraintException if payments exist — cancel instead. */
    @Delete
    int delete(Invoice invoice);

    @Insert
    List<Long> insertItems(List<InvoiceItem> items);

    @Query("DELETE FROM invoice_items WHERE invoice_id = :invoiceId")
    int deleteItems(long invoiceId);

    @Query("SELECT * FROM invoices WHERE id = :id")
    Invoice getById(long id);

    @Query("SELECT * FROM invoices WHERE quotation_id = :quotationId LIMIT 1")
    Invoice getByQuotationId(long quotationId);

    @Query("SELECT * FROM invoices WHERE quotation_id = :quotationId LIMIT 1")
    LiveData<Invoice> observeByQuotationId(long quotationId);

    @Query("SELECT * FROM invoice_items WHERE invoice_id = :invoiceId ORDER BY position")
    List<InvoiceItem> getItems(long invoiceId);

    @Transaction
    @Query("SELECT * FROM invoices WHERE id = :id")
    InvoiceWithItems getWithItems(long id);

    @Transaction
    @Query("SELECT * FROM invoices WHERE id = :id")
    LiveData<InvoiceWithItems> observeWithItems(long id);

    /** Stores the cached paid amount and status (pass InvoiceStatus.name()). Called inside the payment transaction. */
    @Query("UPDATE invoices SET amount_paid_paise = :paidPaise, status = :status, updated_at = :now WHERE id = :id")
    int updatePaidAndStatus(long id, long paidPaise, String status, long now);

    @Query("SELECT " + LIST_COLUMNS + "FROM invoices i JOIN customers c ON c.id = i.customer_id "
            + "WHERE (:query = '' OR i.invoice_number LIKE '%' || :query || '%' OR c.name LIKE '%' || :query || '%') "
            + "AND (:status = '' OR i.status = :status) "
            + "AND i.invoice_date BETWEEN :fromDay AND :toDay "
            + "ORDER BY i.invoice_date DESC, i.id DESC")
    LiveData<List<InvoiceListItem>> observeList(String query, String status, long fromDay, long toDay);

    @Query("SELECT " + LIST_COLUMNS + "FROM invoices i JOIN customers c ON c.id = i.customer_id "
            + "WHERE i.customer_id = :customerId ORDER BY i.invoice_date DESC, i.id DESC")
    LiveData<List<InvoiceListItem>> observeForCustomer(long customerId);

    /** Every invoice that still has money to collect (pending payment tracker). */
    @Query("SELECT " + LIST_COLUMNS + "FROM invoices i JOIN customers c ON c.id = i.customer_id "
            + "WHERE i.status IN ('UNPAID','PARTIALLY_PAID') AND i.total_paise > i.amount_paid_paise "
            + "ORDER BY i.due_date ASC, i.id ASC")
    LiveData<List<InvoiceListItem>> observeOpen();

    /** Same as observeOpen() but synchronous — used by the reminder worker. */
    @Query("SELECT " + LIST_COLUMNS + "FROM invoices i JOIN customers c ON c.id = i.customer_id "
            + "WHERE i.status IN ('UNPAID','PARTIALLY_PAID') AND i.total_paise > i.amount_paid_paise "
            + "ORDER BY i.due_date ASC, i.id ASC")
    List<InvoiceListItem> getOpenNow();

    /** Customer-wise outstanding, largest first. */
    @Query("SELECT c.id AS customerId, c.name AS name, SUM(i.total_paise - i.amount_paid_paise) AS amountPaise "
            + "FROM invoices i JOIN customers c ON c.id = i.customer_id "
            + "WHERE i.status IN ('UNPAID','PARTIALLY_PAID') "
            + "GROUP BY c.id HAVING amountPaise > 0 ORDER BY amountPaise DESC")
    LiveData<List<CustomerAmount>> observeOutstandingByCustomer();

    @Query("SELECT COUNT(*) FROM invoices WHERE invoice_number = :number")
    int countWithNumber(String number);

    // ---- Phase 5+ ----

    /** All invoices in a date range, synchronous (reports, CSV export). */
    @Query("SELECT " + LIST_COLUMNS + "FROM invoices i JOIN customers c ON c.id = i.customer_id "
            + "WHERE i.invoice_date BETWEEN :fromDay AND :toDay ORDER BY i.invoice_date, i.id")
    List<InvoiceListItem> getListBetween(long fromDay, long toDay);

    /** Open invoices of one customer, oldest due first — used by the payment form. */
    @Query("SELECT " + LIST_COLUMNS + "FROM invoices i JOIN customers c ON c.id = i.customer_id "
            + "WHERE i.customer_id = :customerId AND i.status IN ('UNPAID','PARTIALLY_PAID') "
            + "AND i.total_paise > i.amount_paid_paise ORDER BY i.due_date, i.id")
    List<InvoiceListItem> getOpenForCustomer(long customerId);

    @Query("SELECT c.id AS customerId, c.name AS name, SUM(i.total_paise - i.amount_paid_paise) AS amountPaise "
            + "FROM invoices i JOIN customers c ON c.id = i.customer_id "
            + "WHERE i.status IN ('UNPAID','PARTIALLY_PAID') "
            + "GROUP BY c.id HAVING amountPaise > 0 ORDER BY amountPaise DESC")
    List<CustomerAmount> getOutstandingByCustomer();

    @Query("SELECT " + LIST_COLUMNS + "FROM invoices i JOIN customers c ON c.id = i.customer_id WHERE i.id = :id")
    InvoiceListItem getListItem(long id);
}
