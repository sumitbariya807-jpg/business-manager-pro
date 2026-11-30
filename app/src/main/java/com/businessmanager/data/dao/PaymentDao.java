package com.businessmanager.data.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Update;

import com.businessmanager.data.entity.Payment;
import com.businessmanager.data.model.PaymentListItem;

import java.util.List;

@Dao
public interface PaymentDao {

    String LIST_COLUMNS = "p.id AS id, p.receipt_number AS receiptNumber, p.customer_id AS customerId, "
            + "c.name AS customerName, p.invoice_id AS invoiceId, i.invoice_number AS invoiceNumber, "
            + "p.payment_date AS paymentDate, p.amount_paise AS amountPaise, p.mode AS mode, "
            + "p.transaction_reference AS transactionReference ";
    String LIST_FROM = "FROM payments p JOIN customers c ON c.id = p.customer_id "
            + "LEFT JOIN invoices i ON i.id = p.invoice_id ";

    @Insert
    long insert(Payment payment);

    @Update
    int update(Payment payment);

    @Delete
    int delete(Payment payment);

    @Query("SELECT * FROM payments WHERE id = :id")
    Payment getById(long id);

    @Query("SELECT COUNT(*) FROM payments WHERE receipt_number = :number")
    int countWithNumber(String number);

    /** Source of truth for "amount paid" on an invoice. */
    @Query("SELECT COALESCE(SUM(amount_paise), 0) FROM payments WHERE invoice_id = :invoiceId")
    long sumForInvoice(long invoiceId);

    @Query("SELECT COUNT(*) FROM payments WHERE invoice_id = :invoiceId")
    int countForInvoice(long invoiceId);

    /**
     * Possible duplicate: same customer, same date and same amount — or the same
     * non-empty transaction reference used before.
     */
    @Query("SELECT * FROM payments WHERE id != :excludeId AND ("
            + "(customer_id = :customerId AND payment_date = :paymentDate AND amount_paise = :amountPaise) "
            + "OR (:reference IS NOT NULL AND :reference != '' AND transaction_reference = :reference)) LIMIT 1")
    Payment findPossibleDuplicate(long customerId, long paymentDate, long amountPaise, String reference, long excludeId);

    @Query("SELECT " + LIST_COLUMNS + LIST_FROM
            + "WHERE (:query = '' OR p.receipt_number LIKE '%' || :query || '%' OR c.name LIKE '%' || :query || '%' "
            + "  OR i.invoice_number LIKE '%' || :query || '%' OR p.transaction_reference LIKE '%' || :query || '%') "
            + "AND (:mode = '' OR p.mode = :mode) "
            + "AND p.payment_date BETWEEN :fromDay AND :toDay "
            + "ORDER BY p.payment_date DESC, p.id DESC")
    LiveData<List<PaymentListItem>> observeList(String query, String mode, long fromDay, long toDay);

    @Query("SELECT " + LIST_COLUMNS + LIST_FROM + "WHERE p.invoice_id = :invoiceId ORDER BY p.payment_date, p.id")
    LiveData<List<PaymentListItem>> observeForInvoice(long invoiceId);

    @Query("SELECT " + LIST_COLUMNS + LIST_FROM + "WHERE p.customer_id = :customerId ORDER BY p.payment_date DESC, p.id DESC")
    LiveData<List<PaymentListItem>> observeForCustomer(long customerId);

    @Query("SELECT " + LIST_COLUMNS + LIST_FROM
            + "WHERE p.payment_date BETWEEN :fromDay AND :toDay ORDER BY p.payment_date DESC, p.id DESC LIMIT :limit")
    List<PaymentListItem> getRecent(long fromDay, long toDay, int limit);

    // ---- Phase 6+ ----

    @Query("SELECT " + LIST_COLUMNS + LIST_FROM
            + "WHERE p.payment_date BETWEEN :fromDay AND :toDay ORDER BY p.payment_date, p.id")
    List<PaymentListItem> getBetween(long fromDay, long toDay);

    /** Money received per payment mode (CASH, UPI ...). */
    @Query("SELECT mode AS category, SUM(amount_paise) AS totalPaise FROM payments "
            + "WHERE payment_date BETWEEN :fromDay AND :toDay GROUP BY mode ORDER BY totalPaise DESC")
    List<com.businessmanager.data.model.CategoryTotal> totalsByMode(long fromDay, long toDay);

    @Query("SELECT " + LIST_COLUMNS + LIST_FROM + "WHERE p.id = :id")
    PaymentListItem getListItem(long id);

    @Query("SELECT " + LIST_COLUMNS + LIST_FROM + "WHERE p.invoice_id = :invoiceId ORDER BY p.payment_date, p.id")
    List<PaymentListItem> getForInvoice(long invoiceId);
}
