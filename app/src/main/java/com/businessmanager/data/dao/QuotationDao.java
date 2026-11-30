package com.businessmanager.data.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Transaction;
import androidx.room.Update;

import com.businessmanager.data.entity.Quotation;
import com.businessmanager.data.entity.QuotationItem;
import com.businessmanager.data.model.QuotationListItem;
import com.businessmanager.data.model.QuotationWithItems;

import java.util.List;

@Dao
public interface QuotationDao {

    @Insert
    long insert(Quotation quotation);

    @Update
    int update(Quotation quotation);

    @Delete
    int delete(Quotation quotation);

    @Insert
    List<Long> insertItems(List<QuotationItem> items);

    @Query("DELETE FROM quotation_items WHERE quotation_id = :quotationId")
    int deleteItems(long quotationId);

    @Query("SELECT * FROM quotations WHERE id = :id")
    Quotation getById(long id);

    @Query("SELECT * FROM quotation_items WHERE quotation_id = :quotationId ORDER BY position")
    List<QuotationItem> getItems(long quotationId);

    @Transaction
    @Query("SELECT * FROM quotations WHERE id = :id")
    QuotationWithItems getWithItems(long id);

    @Transaction
    @Query("SELECT * FROM quotations WHERE id = :id")
    LiveData<QuotationWithItems> observeWithItems(long id);

    @Query("UPDATE quotations SET status = :status, updated_at = :now WHERE id = :id")
    int updateStatus(long id, String status, long now);

    /**
     * List with customer name and converted invoice (if any).
     * Filters: text (number, customer, project), status ("" = all), date range (epoch days).
     */
    @Query("SELECT q.id AS id, q.quotation_number AS quotationNumber, q.customer_id AS customerId, "
            + "c.name AS customerName, q.quotation_date AS quotationDate, q.project_name AS projectName, "
            + "q.status AS status, q.grand_total_paise AS grandTotalPaise, "
            + "i.id AS invoiceId, i.invoice_number AS invoiceNumber "
            + "FROM quotations q "
            + "JOIN customers c ON c.id = q.customer_id "
            + "LEFT JOIN invoices i ON i.quotation_id = q.id "
            + "WHERE (:query = '' OR q.quotation_number LIKE '%' || :query || '%' "
            + "  OR c.name LIKE '%' || :query || '%' OR q.project_name LIKE '%' || :query || '%') "
            + "AND (:status = '' OR q.status = :status) "
            + "AND q.quotation_date BETWEEN :fromDay AND :toDay "
            + "ORDER BY q.quotation_date DESC, q.id DESC")
    LiveData<List<QuotationListItem>> observeList(String query, String status, long fromDay, long toDay);

    @Query("SELECT q.id AS id, q.quotation_number AS quotationNumber, q.customer_id AS customerId, "
            + "c.name AS customerName, q.quotation_date AS quotationDate, q.project_name AS projectName, "
            + "q.status AS status, q.grand_total_paise AS grandTotalPaise, "
            + "i.id AS invoiceId, i.invoice_number AS invoiceNumber "
            + "FROM quotations q JOIN customers c ON c.id = q.customer_id "
            + "LEFT JOIN invoices i ON i.quotation_id = q.id "
            + "WHERE q.customer_id = :customerId ORDER BY q.quotation_date DESC, q.id DESC")
    LiveData<List<QuotationListItem>> observeForCustomer(long customerId);

    @Query("SELECT COUNT(*) FROM quotations WHERE quotation_date BETWEEN :fromDay AND :toDay")
    int countBetween(long fromDay, long toDay);

    @Query("SELECT COUNT(*) FROM quotations WHERE quotation_number = :number")
    int countWithNumber(String number);

    // ---- Phase 10 (CSV) ----

    @Query("SELECT q.id AS id, q.quotation_number AS quotationNumber, q.customer_id AS customerId, "
            + "c.name AS customerName, q.quotation_date AS quotationDate, q.project_name AS projectName, "
            + "q.status AS status, q.grand_total_paise AS grandTotalPaise, "
            + "i.id AS invoiceId, i.invoice_number AS invoiceNumber "
            + "FROM quotations q JOIN customers c ON c.id = q.customer_id "
            + "LEFT JOIN invoices i ON i.quotation_id = q.id ORDER BY q.quotation_date, q.id")
    List<QuotationListItem> getAllList();
}
