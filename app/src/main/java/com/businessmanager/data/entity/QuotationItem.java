package com.businessmanager.data.entity;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/**
 * One line on a quotation. Deleting a quotation deletes its items (CASCADE).
 * Quantity is stored in thousandths: 2.5 kg = 2500, 500 sq. ft. = 500000.
 */
@Entity(tableName = "quotation_items",
        foreignKeys = {
                @ForeignKey(entity = Quotation.class, parentColumns = "id",
                        childColumns = "quotation_id", onDelete = ForeignKey.CASCADE)
        },
        indices = {@Index("quotation_id")})
public class QuotationItem {

    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    public long id;

    @ColumnInfo(name = "quotation_id")
    public long quotationId;

    /** Display order, starting at 0. */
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

    /** pcs, sq. ft., ft., kg, hours, days, series, lot ... */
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

    /** quantity x rate, rounded to the paisa. Recalculated on save. */
    @ColumnInfo(name = "amount_paise")
    public long amountPaise;

    /** true = OPTIONAL UPGRADE, printed in its own section. */
    @ColumnInfo(name = "is_optional")
    public boolean isOptional;

    /** For optional upgrades: has the customer chosen it? Only then is it in the total. */
    @ColumnInfo(name = "is_selected")
    public boolean isSelected;

    public QuotationItem() {
    }
}
