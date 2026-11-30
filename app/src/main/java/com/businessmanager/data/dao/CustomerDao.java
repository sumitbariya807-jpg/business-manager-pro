package com.businessmanager.data.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Update;

import com.businessmanager.data.entity.Customer;
import com.businessmanager.data.model.CustomerSummary;

import java.util.List;

@Dao
public interface CustomerDao {

    @Insert(onConflict = OnConflictStrategy.ABORT)
    long insert(Customer customer);

    @Update
    int update(Customer customer);

    /** Fails with SQLiteConstraintException if the customer has quotations, invoices or payments. */
    @Delete
    int delete(Customer customer);

    @Query("SELECT * FROM customers WHERE id = :id")
    Customer getById(long id);

    @Query("SELECT * FROM customers WHERE id = :id")
    LiveData<Customer> observeById(long id);

    @Query("SELECT * FROM customers WHERE is_archived = 0 ORDER BY name COLLATE NOCASE")
    LiveData<List<Customer>> observeActive();

    /** Exact phone match among active customers — used to warn about duplicates. */
    @Query("SELECT * FROM customers WHERE phone = :phone AND phone != '' AND id != :excludeId LIMIT 1")
    Customer findByPhone(String phone, long excludeId);

    @Query("SELECT COUNT(*) FROM customers")
    int count();

    /** Shared SELECT for customer rows with live totals. */
    String SUMMARY_SELECT = "SELECT c.id AS id, c.name AS name, c.phone AS phone, c.company_name AS companyName, "
            + "c.is_archived AS isArchived, "
            + "COALESCE((SELECT SUM(i.total_paise) FROM invoices i WHERE i.customer_id = c.id "
            + "  AND i.status NOT IN ('DRAFT','CANCELLED')), 0) AS totalInvoicedPaise, "
            + "COALESCE((SELECT SUM(p.amount_paise) FROM payments p WHERE p.customer_id = c.id), 0) "
            + "  AS totalReceivedPaise, "
            + "COALESCE((SELECT SUM(i.total_paise - i.amount_paid_paise) FROM invoices i "
            + "  WHERE i.customer_id = c.id AND i.status IN ('UNPAID','PARTIALLY_PAID')), 0) AS outstandingPaise, "
            + "NULLIF(MAX(COALESCE((SELECT MAX(q.quotation_date) FROM quotations q WHERE q.customer_id = c.id), 0), "
            + "  COALESCE((SELECT MAX(i.invoice_date) FROM invoices i WHERE i.customer_id = c.id), 0), "
            + "  COALESCE((SELECT MAX(p.payment_date) FROM payments p WHERE p.customer_id = c.id), 0)), 0) "
            + "  AS lastTransactionDate "
            + "FROM customers c ";

    String SEARCH_WHERE = "WHERE (:includeArchived = 1 OR c.is_archived = 0) AND (:query = '' "
            + "  OR c.name LIKE '%' || :query || '%' OR c.phone LIKE '%' || :query || '%' "
            + "  OR c.company_name LIKE '%' || :query || '%') "
            + "ORDER BY c.is_archived, c.name COLLATE NOCASE";

    /** Search matches name, phone or company/building name. Pass "" to list everyone. */
    @Query(SUMMARY_SELECT + SEARCH_WHERE)
    LiveData<List<CustomerSummary>> observeSummaries(String query, boolean includeArchived);

    @Query(SUMMARY_SELECT + SEARCH_WHERE)
    List<CustomerSummary> searchSummaries(String query, boolean includeArchived);

    @Query(SUMMARY_SELECT + "WHERE c.id = :customerId")
    LiveData<CustomerSummary> observeSummary(long customerId);

    @Query(SUMMARY_SELECT + "WHERE c.id = :customerId")
    CustomerSummary getSummary(long customerId);

    // ---- Phase 6+ ----

    @Query("SELECT * FROM customers WHERE is_archived = 0 ORDER BY name COLLATE NOCASE")
    List<Customer> getActive();
}
