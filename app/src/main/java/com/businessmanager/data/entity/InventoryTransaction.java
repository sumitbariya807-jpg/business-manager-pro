package com.businessmanager.data.entity;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/** A stock movement for an inventory item (rented out, returned, damaged ...). */
@Entity(tableName = "inventory_transactions",
        foreignKeys = {
                @ForeignKey(entity = InventoryItem.class, parentColumns = "id",
                        childColumns = "inventory_item_id", onDelete = ForeignKey.CASCADE),
                @ForeignKey(entity = Purchase.class, parentColumns = "id",
                        childColumns = "purchase_id", onDelete = ForeignKey.SET_NULL)
        },
        indices = {@Index("inventory_item_id"), @Index("purchase_id")})
public class InventoryTransaction {

    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    public long id;

    @ColumnInfo(name = "inventory_item_id")
    public long inventoryItemId;

    @NonNull
    @ColumnInfo(name = "type")
    public InventoryTxnType type = InventoryTxnType.ADJUSTMENT;

    /** Always positive; the type says which direction stock moves. */
    @ColumnInfo(name = "quantity_milli")
    public long quantityMilli;

    @ColumnInfo(name = "transaction_date")
    public long transactionDate;

    @Nullable
    @ColumnInfo(name = "purchase_id")
    public Long purchaseId;

    @Nullable
    @ColumnInfo(name = "notes")
    public String notes;

    @ColumnInfo(name = "created_at")
    public long createdAt;

    public InventoryTransaction() {
    }
}
