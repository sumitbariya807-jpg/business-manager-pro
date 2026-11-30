package com.businessmanager.data.entity;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/**
 * Equipment you own and rent out (chairs, coolers, fans...). Quantities in thousandths.
 * available = total - rented - damaged (+ borrowed items you are holding).
 */
@Entity(tableName = "inventory_items", indices = {@Index(value = "name", unique = true)})
public class InventoryItem {

    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    public long id;

    @NonNull
    @ColumnInfo(name = "name")
    public String name = "";

    @Nullable
    @ColumnInfo(name = "category")
    public PurchaseCategory category;

    @NonNull
    @ColumnInfo(name = "unit")
    public String unit = "pcs";

    @ColumnInfo(name = "total_qty_milli")
    public long totalQtyMilli;

    @ColumnInfo(name = "available_qty_milli")
    public long availableQtyMilli;

    @ColumnInfo(name = "borrowed_qty_milli")
    public long borrowedQtyMilli;

    @ColumnInfo(name = "rented_qty_milli")
    public long rentedQtyMilli;

    @ColumnInfo(name = "damaged_qty_milli")
    public long damagedQtyMilli;

    /** Average purchase price per unit. */
    @ColumnInfo(name = "purchase_price_paise")
    public long purchasePricePaise;

    /** Your standard rental rate per unit. */
    @ColumnInfo(name = "rental_rate_paise")
    public long rentalRatePaise;

    @Nullable
    @ColumnInfo(name = "notes")
    public String notes;

    @ColumnInfo(name = "created_at")
    public long createdAt;

    @ColumnInfo(name = "updated_at")
    public long updatedAt;

    public InventoryItem() {
    }
}
