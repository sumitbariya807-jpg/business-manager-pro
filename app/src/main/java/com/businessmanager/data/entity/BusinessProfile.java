package com.businessmanager.data.entity;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

/** Your business details printed on quotations, invoices and receipts. Always one row, id = 1. */
@Entity(tableName = "business_profile")
public class BusinessProfile {

    public static final int SINGLETON_ID = 1;

    @PrimaryKey
    @ColumnInfo(name = "id")
    public int id = SINGLETON_ID;

    @NonNull
    @ColumnInfo(name = "business_name")
    public String businessName = "";

    @NonNull
    @ColumnInfo(name = "address")
    public String address = "";

    @NonNull
    @ColumnInfo(name = "phone")
    public String phone = "";

    @NonNull
    @ColumnInfo(name = "email")
    public String email = "";

    @Nullable
    @ColumnInfo(name = "gstin")
    public String gstin;

    /** content:// URI of the logo picked with the Photo Picker (copied into app storage). */
    @Nullable
    @ColumnInfo(name = "logo_uri")
    public String logoUri;

    @NonNull
    @ColumnInfo(name = "default_quotation_terms")
    public String defaultQuotationTerms = "";

    @NonNull
    @ColumnInfo(name = "default_invoice_terms")
    public String defaultInvoiceTerms = "";

    /** Bank / UPI details printed on invoices. */
    @NonNull
    @ColumnInfo(name = "bank_details")
    public String bankDetails = "";

    @ColumnInfo(name = "updated_at")
    public long updatedAt;

    public BusinessProfile() {
    }
}
