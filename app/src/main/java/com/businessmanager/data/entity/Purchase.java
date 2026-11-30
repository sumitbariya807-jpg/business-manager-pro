package com.businessmanager.data.entity;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/**
 * Something you bought: materials, equipment, tools. {@link #accountingType} decides how it
 * affects Profit &amp; Loss, so an equipment purchase is not wrongly treated as an expense.
 */
@Entity(tableName = "purchases",
        foreignKeys = {
                @ForeignKey(entity = Supplier.class, parentColumns = "id",
                        childColumns = "supplier_id", onDelete = ForeignKey.SET_NULL),
                @ForeignKey(entity = InventoryItem.class, parentColumns = "id",
                        childColumns = "inventory_item_id", onDelete = ForeignKey.SET_NULL)
        },
        indices = {
                @Index("supplier_id"),
                @Index("inventory_item_id"),
                @Index("purchase_date"),
                @Index("category")
        })
public class Purchase {

    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    public long id;

    @NonNull
    @ColumnInfo(name = "item_name")
    public String itemName = "";

    @NonNull
    @ColumnInfo(name = "category")
    public PurchaseCategory category = PurchaseCategory.OTHER;

    @ColumnInfo(name = "quantity_milli")
    public long quantityMilli;

    @NonNull
    @ColumnInfo(name = "unit")
    public String unit = "pcs";

    @ColumnInfo(name = "rate_paise")
    public long ratePaise;

    @ColumnInfo(name = "total_paise")
    public long totalPaise;

    @Nullable
    @ColumnInfo(name = "supplier_id")
    public Long supplierId;

    @Nullable
    @ColumnInfo(name = "vendor_name")
    public String vendorName;

    @ColumnInfo(name = "purchase_date")
    public long purchaseDate;

    @NonNull
    @ColumnInfo(name = "accounting_type")
    public AccountingType accountingType = AccountingType.EXPENSE;

    /** Paid to supplier so far. Remaining payable = total - paid. */
    @ColumnInfo(name = "amount_paid_paise")
    public long amountPaidPaise;

    @Nullable
    @ColumnInfo(name = "attachment_uri")
    public String attachmentUri;

    @Nullable
    @ColumnInfo(name = "inventory_item_id")
    public Long inventoryItemId;

    @Nullable
    @ColumnInfo(name = "notes")
    public String notes;

    @ColumnInfo(name = "created_at")
    public long createdAt;

    @ColumnInfo(name = "updated_at")
    public long updatedAt;

    public Purchase() {
    }

    public long payablePaise() {
        return totalPaise - amountPaidPaise;
    }
}
