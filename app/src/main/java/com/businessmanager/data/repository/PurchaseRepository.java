package com.businessmanager.data.repository;

import android.app.Application;

import androidx.annotation.WorkerThread;
import androidx.lifecycle.LiveData;

import com.businessmanager.data.database.AppDatabase;
import com.businessmanager.data.entity.AccountingType;
import com.businessmanager.data.entity.AuditAction;
import com.businessmanager.data.entity.InventoryTxnType;
import com.businessmanager.data.entity.Purchase;
import com.businessmanager.data.model.CategoryTotal;
import com.businessmanager.utils.MoneyUtils;

import java.util.List;

/**
 * Purchases of materials and equipment. When an ASSET purchase is linked to an inventory item,
 * the stock is increased in the same transaction (and adjusted if the purchase is edited/deleted).
 */
public class PurchaseRepository extends BaseRepository {

    private final InventoryRepository inventory;

    public PurchaseRepository(Application app) {
        this(AppDatabase.getInstance(app));
    }

    public PurchaseRepository(AppDatabase db) {
        super(db);
        inventory = new InventoryRepository(db);
    }

    /** @param category "" for all, or a PurchaseCategory name */
    public LiveData<List<Purchase>> observeList(long fromDay, long toDay, String category, String query) {
        return db.purchaseDao().observeList(fromDay, toDay, category == null ? "" : category,
                query == null ? "" : query.trim());
    }

    @WorkerThread
    public List<CategoryTotal> totalsByCategorySync(long fromDay, long toDay) {
        return db.purchaseDao().totalsByCategory(fromDay, toDay);
    }

    @WorkerThread
    public List<CategoryTotal> totalsByItemSync(long fromDay, long toDay) {
        return db.purchaseDao().totalsByItem(fromDay, toDay);
    }

    @WorkerThread
    public RepoResult<Long> saveSync(Purchase p) {
        return tx(() -> {
            p.itemName = trimToEmpty(p.itemName);
            p.unit = trimToEmpty(p.unit).isEmpty() ? "pcs" : p.unit.trim();
            p.vendorName = trimToNull(p.vendorName);
            p.notes = trimToNull(p.notes);
            require(!p.itemName.isEmpty(), "Item name is required");
            require(p.quantityMilli > 0, "Quantity must be more than zero");
            require(p.ratePaise >= 0, "Rate cannot be negative");
            require(p.purchaseDate > 0, "Purchase date is required");
            p.totalPaise = MoneyUtils.multiplyQuantity(p.quantityMilli, p.ratePaise);
            require(p.amountPaidPaise >= 0 && p.amountPaidPaise <= p.totalPaise,
                    "Amount paid must be between Rs. 0 and the purchase total");
            require(p.supplierId == null || db.supplierDao().getById(p.supplierId) != null,
                    "Supplier no longer exists");
            if (p.accountingType != AccountingType.ASSET) {
                p.inventoryItemId = null; // only assets go into inventory
            }
            long now = now();
            p.updatedAt = now;
            if (p.id == 0) {
                p.createdAt = now;
                p.id = db.purchaseDao().insert(p);
                if (p.inventoryItemId != null) {
                    inventory.moveStockInTx(p.inventoryItemId, InventoryTxnType.PURCHASE, p.quantityMilli,
                            p.purchaseDate, p.id, "Purchased");
                }
                audit("purchase", p.id, AuditAction.CREATE, p.itemName + " " + MoneyUtils.format(p.totalPaise)
                        + " (" + p.accountingType.name() + ")");
            } else {
                Purchase old = db.purchaseDao().getById(p.id);
                if (old == null) throw BusinessException.notFound("Purchase no longer exists");
                p.createdAt = old.createdAt;
                reverseStock(old, "Purchase edited");
                db.purchaseDao().update(p);
                if (p.inventoryItemId != null) {
                    inventory.moveStockInTx(p.inventoryItemId, InventoryTxnType.PURCHASE, p.quantityMilli,
                            p.purchaseDate, p.id, "Purchase edited");
                }
                audit("purchase", p.id, AuditAction.UPDATE, p.itemName + " " + MoneyUtils.format(p.totalPaise)
                        + " (was " + MoneyUtils.format(old.totalPaise) + ")");
            }
            return p.id;
        }, null);
    }

    /** Records money paid to the supplier for this purchase. */
    @WorkerThread
    public RepoResult<Boolean> recordSupplierPaymentSync(long purchaseId, long amountPaise) {
        return tx(() -> {
            Purchase p = db.purchaseDao().getById(purchaseId);
            if (p == null) throw BusinessException.notFound("Purchase no longer exists");
            require(amountPaise > 0, "Amount must be more than zero");
            require(amountPaise <= p.payablePaise(), "Amount is more than the " +
                    MoneyUtils.format(p.payablePaise()) + " still payable");
            p.amountPaidPaise += amountPaise;
            p.updatedAt = now();
            db.purchaseDao().update(p);
            audit("purchase", p.id, AuditAction.PAYMENT_RECORDED, "Paid supplier " + MoneyUtils.format(amountPaise)
                    + " for " + p.itemName);
            return true;
        }, null);
    }

    @WorkerThread
    public RepoResult<Boolean> deleteSync(long id) {
        return tx(() -> {
            Purchase p = db.purchaseDao().getById(id);
            if (p == null) throw BusinessException.notFound("Purchase no longer exists");
            reverseStock(p, "Purchase deleted");
            db.purchaseDao().delete(p);
            audit("purchase", id, AuditAction.DELETE, "Deleted " + p.itemName + " " + MoneyUtils.format(p.totalPaise));
            return true;
        }, null);
    }

    /** Removes the stock a purchase added. Fails (rolls back) if that stock is rented out or damaged. */
    private void reverseStock(Purchase old, String note) {
        if (old.inventoryItemId != null && old.accountingType == AccountingType.ASSET
                && db.inventoryDao().getItem(old.inventoryItemId) != null) {
            try {
                inventory.moveStockInTx(old.inventoryItemId, InventoryTxnType.ADJUSTMENT, -old.quantityMilli,
                        todayEpochDay(), null, note);
            } catch (IllegalArgumentException e) {
                throw BusinessException.conflict("Some of this stock is rented out or damaged, "
                        + "so the purchase quantity cannot be reduced right now.");
            }
        }
    }
}
