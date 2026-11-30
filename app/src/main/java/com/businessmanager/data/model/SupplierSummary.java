package com.businessmanager.data.model;

import androidx.annotation.Nullable;

/** Supplier with live totals from purchases. */
public class SupplierSummary {
    public long id;
    public String name;
    @Nullable
    public String phone;
    public long totalPurchasedPaise;
    /** Still to be paid to this supplier. */
    public long payablePaise;
}
