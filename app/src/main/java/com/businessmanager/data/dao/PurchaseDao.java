package com.businessmanager.data.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Update;

import com.businessmanager.data.entity.Purchase;
import com.businessmanager.data.model.CategoryTotal;

import java.util.List;

@Dao
public interface PurchaseDao {

    @Insert
    long insert(Purchase purchase);

    @Update
    int update(Purchase purchase);

    @Delete
    int delete(Purchase purchase);

    @Query("SELECT * FROM purchases WHERE id = :id")
    Purchase getById(long id);

    @Query("SELECT * FROM purchases WHERE purchase_date BETWEEN :fromDay AND :toDay "
            + "AND (:category = '' OR category = :category) "
            + "AND (:query = '' OR item_name LIKE '%' || :query || '%' OR vendor_name LIKE '%' || :query || '%') "
            + "ORDER BY purchase_date DESC, id DESC")
    LiveData<List<Purchase>> observeList(long fromDay, long toDay, String category, String query);

    @Query("SELECT * FROM purchases WHERE purchase_date BETWEEN :fromDay AND :toDay "
            + "ORDER BY purchase_date DESC, id DESC LIMIT :limit")
    List<Purchase> getRecent(long fromDay, long toDay, int limit);

    /** Everything bought in the period (cash view of purchases, all accounting types). */
    @Query("SELECT COALESCE(SUM(total_paise), 0) FROM purchases WHERE purchase_date BETWEEN :fromDay AND :toDay")
    long total(long fromDay, long toDay);

    /** Purchases that reduce profit: EXPENSE and JOB_MATERIAL only. ASSET purchases are excluded. */
    @Query("SELECT COALESCE(SUM(total_paise), 0) FROM purchases WHERE purchase_date BETWEEN :fromDay AND :toDay "
            + "AND accounting_type IN ('EXPENSE','JOB_MATERIAL')")
    long totalCharged(long fromDay, long toDay);

    @Query("SELECT COALESCE(SUM(total_paise - amount_paid_paise), 0) FROM purchases")
    long totalPayable();

    @Query("SELECT category AS category, SUM(total_paise) AS totalPaise FROM purchases "
            + "WHERE purchase_date BETWEEN :fromDay AND :toDay GROUP BY category ORDER BY totalPaise DESC")
    List<CategoryTotal> totalsByCategory(long fromDay, long toDay);

    @Query("SELECT item_name AS category, SUM(total_paise) AS totalPaise FROM purchases "
            + "WHERE purchase_date BETWEEN :fromDay AND :toDay GROUP BY item_name COLLATE NOCASE ORDER BY totalPaise DESC")
    List<CategoryTotal> totalsByItem(long fromDay, long toDay);

    // ---- Phase 8+ ----

    @Query("SELECT * FROM purchases WHERE purchase_date BETWEEN :fromDay AND :toDay ORDER BY purchase_date, id")
    List<Purchase> getBetween(long fromDay, long toDay);

    /** Total of one accounting type (ASSET / EXPENSE / JOB_MATERIAL) in the period. */
    @Query("SELECT COALESCE(SUM(total_paise), 0) FROM purchases WHERE purchase_date BETWEEN :fromDay AND :toDay "
            + "AND accounting_type = :type")
    long totalByType(long fromDay, long toDay, String type);

    /**
     * Money paid to suppliers for purchases dated in the period (cash outflow).
     * Supplier payments are counted on the purchase date.
     */
    @Query("SELECT COALESCE(SUM(amount_paid_paise), 0) FROM purchases WHERE purchase_date BETWEEN :fromDay AND :toDay")
    long paidBetween(long fromDay, long toDay);

    @Query("SELECT * FROM purchases WHERE supplier_id = :supplierId ORDER BY purchase_date DESC, id DESC")
    LiveData<List<Purchase>> observeForSupplier(long supplierId);

    @Query("SELECT * FROM purchases WHERE supplier_id = :supplierId ORDER BY purchase_date DESC, id DESC")
    List<Purchase> getForSupplier(long supplierId);
}
