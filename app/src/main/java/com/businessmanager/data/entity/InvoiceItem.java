package com.businessmanager.data.entity;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/** One line on an invoice. Deleting an invoice deletes its items (CASCADE). */
@Entity(tableName = "invoice_items",
        foreignKeys = {
                @ForeignKey(entity = Invoice.class, parentColumns = "id",
                        childColumns = "invoice_id", onDelete = ForeignKey.CASCADE)
        },
        indices = {@Index("invoice_id")})
public class InvoiceItem {

    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    public long id;

    @ColumnInfo(name = "invoice_id")
    public long invoiceId;

    @ColumnInfo(name = "position")
    public int position;

    @NonNull
    @ColumnInfo(name = "item_name")
    public String itemName = "";

    @Nullable
    @ColumnInfo(name = "description")
    public String description;

    @ColumnInfo(name = "quantity_milli")
    public long quantityMilli;

    @NonNull
    @ColumnInfo(name = "unit")
    public String unit = "pcs";

    @ColumnInfo(name = "rate_paise")
    public long ratePaise;

    /**
     * Rental days (whole days, at least 1). Amount = quantity × rate × days.
     * Shown for items charged per piece (unit "pcs"); other units keep 1.
     */
    @ColumnInfo(name = "days", defaultValue = "1")
    public int days = 1;

    @ColumnInfo(name = "amount_paise")
    public long amountPaise;

    public InvoiceItem() {
    }
}
