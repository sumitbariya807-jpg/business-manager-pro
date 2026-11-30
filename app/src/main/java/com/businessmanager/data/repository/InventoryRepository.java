package com.businessmanager.data.repository;

import android.app.Application;

import androidx.annotation.WorkerThread;
import androidx.lifecycle.LiveData;

import com.businessmanager.data.database.AppDatabase;
import com.businessmanager.data.entity.AuditAction;
import com.businessmanager.data.entity.InventoryItem;
import com.businessmanager.data.entity.InventoryTransaction;
import com.businessmanager.data.entity.InventoryTxnType;
import com.businessmanager.utils.StockCalculator;

import java.util.List;

public class InventoryRepository extends BaseRepository {

    public InventoryRepository(Application app) {
        this(AppDatabase.getInstance(app));
    }

    public InventoryRepository(AppDatabase db) {
        super(db);
    }

    public LiveData<List<InventoryItem>> observeItems(String query) {
        return db.inventoryDao().observeItems(query == null ? "" : query.trim());
    }

    public LiveData<List<InventoryTransaction>> observeTransactions(long itemId) {
        return db.inventoryDao().observeTransactions(itemId);
    }

    /**
     * Saves item details. For a NEW item, totalQtyMilli is the opening stock and becomes available.
     * For an existing item, quantities are NOT changed here — use moveStockSync so every change
     * is recorded as a stock movement.
     */
    @WorkerThread
    public RepoResult<Long> saveItemSync(InventoryItem item) {
        return tx(() -> {
            item.name = trimToEmpty(item.name);
            item.unit = trimToEmpty(item.unit).isEmpty() ? "pcs" : item.unit.trim();
            item.notes = trimToNull(item.notes);
            require(!item.name.isEmpty(), "Item name is required");
            require(item.purchasePricePaise >= 0 && item.rentalRatePaise >= 0, "Prices cannot be negative");
            long now = now();
            item.updatedAt = now;
            if (item.id == 0) {
                require(item.totalQtyMilli >= 0, "Opening quantity cannot be negative");
                item.availableQtyMilli = item.totalQtyMilli;
                item.borrowedQtyMilli = 0;
                item.rentedQtyMilli = 0;
                item.damagedQtyMilli = 0;
                item.createdAt = now;
                item.id = db.inventoryDao().insertItem(item);
                if (item.totalQtyMilli > 0) {
                    logMovement(item.id, InventoryTxnType.ADJUSTMENT, item.totalQtyMilli, todayEpochDay(),
                            null, "Opening stock");
                }
                audit("inventory", item.id, AuditAction.CREATE, "Inventory item " + item.name + " added");
            } else {
                InventoryItem old = db.inventoryDao().getItem(item.id);
                if (old == null) throw BusinessException.notFound("Item no longer exists");
                item.totalQtyMilli = old.totalQtyMilli;
                item.availableQtyMilli = old.availableQtyMilli;
                item.borrowedQtyMilli = old.borrowedQtyMilli;
                item.rentedQtyMilli = old.rentedQtyMilli;
                item.damagedQtyMilli = old.damagedQtyMilli;
                item.createdAt = old.createdAt;
                db.inventoryDao().updateItem(item);
                audit("inventory", item.id, AuditAction.UPDATE, "Inventory item " + item.name + " edited");
            }
            return item.id;
        }, "An inventory item with this name already exists.");
    }

    @WorkerThread
    public RepoResult<Boolean> deleteItemSync(long id) {
        return tx(() -> {
            InventoryItem item = db.inventoryDao().getItem(id);
            if (item == null) throw BusinessException.notFound("Item no longer exists");
            db.inventoryDao().deleteItem(item);
            audit("inventory", id, AuditAction.DELETE, "Inventory item " + item.name + " deleted");
            return true;
        }, null);
    }

    /** Rent out, return, mark damaged ... Refused if it would make any quantity negative. */
    @WorkerThread
    public RepoResult<Boolean> moveStockSync(long itemId, InventoryTxnType type, long qtyMilli,
                                             long dateEpochDay, String notes) {
        return tx(() -> {
            moveStockInTx(itemId, type, qtyMilli, dateEpochDay, null, notes);
            return true;
        }, null);
    }

    void moveStockInTx(long itemId, InventoryTxnType type, long qtyMilli, long day, Long purchaseId, String notes) {
        InventoryItem item = db.inventoryDao().getItem(itemId);
        if (item == null) throw BusinessException.notFound("Inventory item no longer exists");
        StockCalculator.Stock s = StockCalculator.apply(new StockCalculator.Stock(item.totalQtyMilli,
                item.availableQtyMilli, item.borrowedQtyMilli, item.rentedQtyMilli, item.damagedQtyMilli), type, qtyMilli);
        item.totalQtyMilli = s.total;
        item.availableQtyMilli = s.available;
        item.borrowedQtyMilli = s.borrowed;
        item.rentedQtyMilli = s.rented;
        item.damagedQtyMilli = s.damaged;
        item.updatedAt = now();
        db.inventoryDao().updateItem(item);
        logMovement(itemId, type, qtyMilli, day, purchaseId, notes);
    }

    private void logMovement(long itemId, InventoryTxnType type, long qty, long day, Long purchaseId, String notes) {
        InventoryTransaction t = new InventoryTransaction();
        t.inventoryItemId = itemId;
        t.type = type;
        t.quantityMilli = qty;
        t.transactionDate = day;
        t.purchaseId = purchaseId;
        t.notes = trimToNull(notes);
        t.createdAt = now();
        db.inventoryDao().insertTransaction(t);
    }
}
