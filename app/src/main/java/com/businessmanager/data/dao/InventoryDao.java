package com.businessmanager.data.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Update;

import com.businessmanager.data.entity.InventoryItem;
import com.businessmanager.data.entity.InventoryTransaction;

import java.util.List;

@Dao
public interface InventoryDao {

    @Insert
    long insertItem(InventoryItem item);

    @Update
    int updateItem(InventoryItem item);

    /** Also deletes its stock movements (CASCADE). */
    @Delete
    int deleteItem(InventoryItem item);

    @Query("SELECT * FROM inventory_items WHERE id = :id")
    InventoryItem getItem(long id);

    @Query("SELECT * FROM inventory_items WHERE name = :name COLLATE NOCASE LIMIT 1")
    InventoryItem findByName(String name);

    @Query("SELECT * FROM inventory_items WHERE (:query = '' OR name LIKE '%' || :query || '%') "
            + "ORDER BY name COLLATE NOCASE")
    LiveData<List<InventoryItem>> observeItems(String query);

    @Insert
    long insertTransaction(InventoryTransaction txn);

    @Query("SELECT * FROM inventory_transactions WHERE inventory_item_id = :itemId "
            + "ORDER BY transaction_date DESC, id DESC")
    LiveData<List<InventoryTransaction>> observeTransactions(long itemId);

    // ---- Phase 8+ ----

    @Query("SELECT * FROM inventory_items ORDER BY name COLLATE NOCASE")
    List<InventoryItem> getAllItems();

    @Query("SELECT * FROM inventory_items ORDER BY name COLLATE NOCASE")
    LiveData<List<InventoryItem>> observeAllItems();
}
