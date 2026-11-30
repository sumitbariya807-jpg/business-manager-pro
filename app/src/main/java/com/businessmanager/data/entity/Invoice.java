package com.businessmanager.data.entity;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/**
 * A bill / invoice. Revenue is recognised from invoices only (never from quotations).
 *
 * quotation_id has a UNIQUE index: one quotation can be converted into at most ONE invoice,
 * so the same job can never be counted twice.
 *
 * amount_paid_paise is a cached copy of SUM(payments.amount_paise) for this invoice. It is
 * recalculated inside the same database transaction whenever a payment changes.
 */
@Entity(tableName = "invoices",
        foreignKeys = {
                @ForeignKey(entity = Customer.class, parentColumns = "id",
                        childColumns = "customer_id", onDelete = ForeignKey.RESTRICT),
                @ForeignKey(entity = Quotation.class, parentColumns = "id",
                        childColumns = "quotation_id", onDelete = ForeignKey.SET_NULL)
        },
        indices = {
                @Index(value = "invoice_number", unique = true),
                @Index("customer_id"),
                @Index(value = "quotation_id", unique = true),
                @Index("invoice_date"),
                @Index("due_date"),
                @Index("status")
        })
public class Invoice {

    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    public long id;

    @NonNull
    @ColumnInfo(name = "invoice_number")
    public String invoiceNumber = "";

    @ColumnInfo(name = "customer_id")
    public long customerId;

    @Nullable
    @ColumnInfo(name = "quotation_id")
    public Long quotationId;

    @ColumnInfo(name = "invoice_date")
    public long invoiceDate;

    @ColumnInfo(name = "due_date")
    public long dueDate;

    /** Stored status. OVERDUE is never stored — see InvoiceStatusCalculator. */
    @NonNull
    @ColumnInfo(name = "status")
    public InvoiceStatus status = InvoiceStatus.UNPAID;

    @Nullable
    @ColumnInfo(name = "project_name")
    public String projectName;

    @Nullable
    @ColumnInfo(name = "event_location")
    public String eventLocation;

    @ColumnInfo(name = "subtotal_paise")
    public long subtotalPaise;

    @ColumnInfo(name = "discount_paise")
    public long discountPaise;

    @ColumnInfo(name = "tax_rate_bp")
    public int taxRateBp;

    @ColumnInfo(name = "tax_paise")
    public long taxPaise;

    @NonNull
    @ColumnInfo(name = "transport_type")
    public TransportType transportType = TransportType.NONE;

    @ColumnInfo(name = "transport_paise")
    public long transportPaise;

    @ColumnInfo(name = "additional_charges_paise")
    public long additionalChargesPaise;

    @Nullable
    @ColumnInfo(name = "additional_charges_label")
    public String additionalChargesLabel;

    @ColumnInfo(name = "total_paise")
    public long totalPaise;

    @ColumnInfo(name = "amount_paid_paise")
    public long amountPaidPaise;

    @Nullable
    @ColumnInfo(name = "notes")
    public String notes;

    @Nullable
    @ColumnInfo(name = "terms")
    public String terms;

    @Nullable
    @ColumnInfo(name = "cancel_reason")
    public String cancelReason;

    @ColumnInfo(name = "created_at")
    public long createdAt;

    @ColumnInfo(name = "updated_at")
    public long updatedAt;

    public Invoice() {
    }

    /** Remaining Balance = Invoice Total - Total Payments Received Against Invoice */
    public long balancePaise() {
        return totalPaise - amountPaidPaise;
    }
}
