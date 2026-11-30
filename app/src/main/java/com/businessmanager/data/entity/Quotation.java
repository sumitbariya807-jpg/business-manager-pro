package com.businessmanager.data.entity;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/**
 * A quotation (estimate). Quotation values are NEVER counted as revenue.
 *
 * Dates are stored as "epoch days" (LocalDate.toEpochDay()), which has no time-zone problems.
 * Money is in paise. Totals are always recalculated by BillCalculator before saving.
 */
@Entity(tableName = "quotations",
        foreignKeys = {
                @ForeignKey(entity = Customer.class, parentColumns = "id",
                        childColumns = "customer_id", onDelete = ForeignKey.RESTRICT)
        },
        indices = {
                @Index(value = "quotation_number", unique = true),
                @Index("customer_id"),
                @Index("quotation_date"),
                @Index("status")
        })
public class Quotation {

    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = "id")
    public long id;

    @NonNull
    @ColumnInfo(name = "quotation_number")
    public String quotationNumber = "";

    @ColumnInfo(name = "customer_id")
    public long customerId;

    @ColumnInfo(name = "quotation_date")
    public long quotationDate;

    @Nullable
    @ColumnInfo(name = "valid_until")
    public Long validUntil;

    @Nullable
    @ColumnInfo(name = "project_name")
    public String projectName;

    @Nullable
    @ColumnInfo(name = "event_location")
    public String eventLocation;

    @Nullable
    @ColumnInfo(name = "description")
    public String description;

    @NonNull
    @ColumnInfo(name = "status")
    public QuotationStatus status = QuotationStatus.PENDING;

    /** Sum of regular items + SELECTED optional upgrades. */
    @ColumnInfo(name = "subtotal_paise")
    public long subtotalPaise;

    @ColumnInfo(name = "discount_paise")
    public long discountPaise;

    /** 1800 = 18.00%. */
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

    @ColumnInfo(name = "grand_total_paise")
    public long grandTotalPaise;

    /** Total of optional upgrades that are NOT selected (shown separately, not in the total). */
    @ColumnInfo(name = "optional_unselected_paise")
    public long optionalUnselectedPaise;

    @Nullable
    @ColumnInfo(name = "notes")
    public String notes;

    @Nullable
    @ColumnInfo(name = "terms")
    public String terms;

    @ColumnInfo(name = "created_at")
    public long createdAt;

    @ColumnInfo(name = "updated_at")
    public long updatedAt;

    public Quotation() {
    }
}
