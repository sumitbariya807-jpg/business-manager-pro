package com.businessmanager.data.entity;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/**
 * Money RECEIVED from a customer. Payments are cash, not new revenue: they reduce the
 * balance of an invoice whose revenue is already recognised.
 *
 * An invoice that has payments cannot be deleted (RESTRICT) — cancel it instead.
 */
@Entity(tableName = "payments",
        foreignKeys = {
                @ForeignKey(entity = Customer.class, parentColumns = "id",
                        childColumns = "customer_id", onDelete = ForeignKey.RESTRICT),
                @ForeignKey(entity = Invoice.class, parentColumns = "id",
                        childColumns = "invoice_id", onDelete = ForeignKey.RESTRICT)
        },
        indices = {
                @Index(value = "receipt_number", unique = true),
                @Index("customer_id"),
                @Index("invoice_id"),
                @Index("payment_date")
        })
public class Payment {

    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    public long id;

    @NonNull
    @ColumnInfo(name = "receipt_number")
    public String receiptNumber = "";

    @ColumnInfo(name = "customer_id")
    public long customerId;

    /** null = advance / on-account payment not yet allocated to an invoice. */
    @Nullable
    @ColumnInfo(name = "invoice_id")
    public Long invoiceId;

    @ColumnInfo(name = "payment_date")
    public long paymentDate;

    @ColumnInfo(name = "amount_paise")
    public long amountPaise;

    @NonNull
    @ColumnInfo(name = "mode")
    public PaymentMode mode = PaymentMode.CASH;

    /** UPI ref / cheque no. / bank UTR. Stored as null when blank. */
    @Nullable
    @ColumnInfo(name = "transaction_reference")
    public String transactionReference;

    @Nullable
    @ColumnInfo(name = "notes")
    public String notes;

    @ColumnInfo(name = "created_at")
    public long createdAt;

    @ColumnInfo(name = "updated_at")
    public long updatedAt;

    public Payment() {
    }
}
