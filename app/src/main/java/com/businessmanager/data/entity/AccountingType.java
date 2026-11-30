package com.businessmanager.data.entity;

/**
 * How a purchase is treated in Profit &amp; Loss. Chosen by the user for every purchase.
 *
 * ASSET        — equipment you keep and reuse (chairs, coolers, LED lights). Counted in cash
 *                outflow, but NOT deducted from profit as a one-time expense.
 * EXPENSE      — consumed immediately (tape, cable ties, one-time decoration). Deducted from profit.
 * JOB_MATERIAL — bought for a specific event/job. Deducted from profit as cost of materials.
 */
public enum AccountingType {
    ASSET,
    EXPENSE,
    JOB_MATERIAL
}
