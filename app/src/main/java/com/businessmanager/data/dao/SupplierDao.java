package com.businessmanager.data.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Update;

import com.businessmanager.data.entity.Supplier;

import java.util.List;

@Dao
public interface SupplierDao {

    @Insert
    long insert(Supplier supplier);

    @Update
    int update(Supplier supplier);

    /** Linked purchases/expenses keep their data; their supplier_id becomes NULL. */
    @Delete
    int delete(Supplier supplier);

    @Query("SELECT * FROM suppliers WHERE id = :id")
    Supplier getById(long id);

    @Query("SELECT * FROM suppliers WHERE (:query = '' OR name LIKE '%' || :query || '%' "
            + "OR phone LIKE '%' || :query || '%') ORDER BY name COLLATE NOCASE")
    LiveData<List<Supplier>> observeAll(String query);

    /** Total still owed to each supplier across purchases. */
    @Query("SELECT COALESCE(SUM(total_paise - amount_paid_paise), 0) FROM purchases WHERE supplier_id = :supplierId")
    long payableToSupplier(long supplierId);

    // ---- Phase 8+ ----

    @Query("SELECT * FROM suppliers ORDER BY name COLLATE NOCASE")
    List<Supplier> getAll();

    @Query("SELECT * FROM suppliers ORDER BY name COLLATE NOCASE")
    LiveData<List<Supplier>> observeAllSuppliers();

    @Query("SELECT s.id AS id, s.name AS name, s.phone AS phone, "
            + "COALESCE((SELECT SUM(p.total_paise) FROM purchases p WHERE p.supplier_id = s.id), 0) AS totalPurchasedPaise, "
            + "COALESCE((SELECT SUM(p.total_paise - p.amount_paid_paise) FROM purchases p WHERE p.supplier_id = s.id), 0) "
            + "  AS payablePaise "
            + "FROM suppliers s WHERE (:query = '' OR s.name LIKE '%' || :query || '%' OR s.phone LIKE '%' || :query || '%') "
            + "ORDER BY s.name COLLATE NOCASE")
    LiveData<List<com.businessmanager.data.model.SupplierSummary>> observeSummaries(String query);
}
