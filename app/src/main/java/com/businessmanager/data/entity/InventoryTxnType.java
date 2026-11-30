package com.businessmanager.data.entity;

/** Stock movement types for inventory items. Stored in the database as its name (TEXT). Never rename a constant once released. */
public enum InventoryTxnType {
    PURCHASE,
    RENT_OUT,
    RETURN_FROM_RENT,
    BORROW_IN,
    RETURN_BORROWED,
    MARK_DAMAGED,
    REPAIRED,
    ADJUSTMENT;
}
