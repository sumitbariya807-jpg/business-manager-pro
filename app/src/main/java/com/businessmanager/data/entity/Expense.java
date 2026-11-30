package com.businessmanager.data.entity;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/** A running business cost (fuel, labour, rent ...). Always deducted from profit. */
@Entity(tableName = "expenses",
        foreignKeys = {
                @ForeignKey(entity = Supplier.class, parentColumns = "id",
                        childColumns = "supplier_id", onDelete = ForeignKey.SET_NULL)
        },
        indices = {@Index("supplier_id"), @Index("expense_date"), @Index("category")})
public class Expense {

    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    public long id;

    @NonNull
    @ColumnInfo(name = "title")
    public String title = "";

    @NonNull
    @ColumnInfo(name = "category")
    public ExpenseCategory category = ExpenseCategory.OTHER;

    @ColumnInfo(name = "amount_paise")
    public long amountPaise;

    @ColumnInfo(name = "expense_date")
    public long expenseDate;

    @NonNull
    @ColumnInfo(name = "payment_mode")
    public PaymentMode paymentMode = PaymentMode.CASH;

    @Nullable
    @ColumnInfo(name = "description")
    public String description;

    @Nullable
    @ColumnInfo(name = "receipt_uri")
    public String receiptUri;

    @Nullable
    @ColumnInfo(name = "vendor_name")
    public String vendorName;

    @Nullable
    @ColumnInfo(name = "supplier_id")
    public Long supplierId;

    @ColumnInfo(name = "created_at")
    public long createdAt;

    @ColumnInfo(name = "updated_at")
    public long updatedAt;

    public Expense() {
    }
}
