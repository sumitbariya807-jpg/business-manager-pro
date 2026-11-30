package com.businessmanager.utils;

import com.businessmanager.data.entity.InventoryTxnType;

/**
 * Rules for moving inventory stock. Pure Java so it can be unit-tested.
 * All quantities are in thousandths (1 pc = 1000).
 */
public final class StockCalculator {

    private StockCalculator() {
    }

    public static final class Stock {
        public final long total;
        public final long available;
        public final long borrowed;
        public final long rented;
        public final long damaged;

        public Stock(long total, long available, long borrowed, long rented, long damaged) {
            this.total = total;
            this.available = available;
            this.borrowed = borrowed;
            this.rented = rented;
            this.damaged = damaged;
        }
    }

    /**
     * @param qty positive quantity; for ADJUSTMENT it may be negative (stock correction)
     * @throws IllegalArgumentException when the movement would make any quantity negative
     */
    public static Stock apply(Stock s, InventoryTxnType type, long qty) {
        if (type != InventoryTxnType.ADJUSTMENT && qty <= 0) {
            throw new IllegalArgumentException("Quantity must be greater than zero");
        }
        long total = s.total, available = s.available, borrowed = s.borrowed,
                rented = s.rented, damaged = s.damaged;
        switch (type) {
            case PURCHASE:
                total += qty; available += qty; break;
            case RENT_OUT:
                available -= qty; rented += qty; break;
            case RETURN_FROM_RENT:
                rented -= qty; available += qty; break;
            case BORROW_IN:
                borrowed += qty; available += qty; break;
            case RETURN_BORROWED:
                borrowed -= qty; available -= qty; break;
            case MARK_DAMAGED:
                available -= qty; damaged += qty; break;
            case REPAIRED:
                damaged -= qty; available += qty; break;
            case ADJUSTMENT:
            default:
                total += qty; available += qty; break;
        }
        if (total < 0 || available < 0 || borrowed < 0 || rented < 0 || damaged < 0) {
            throw new IllegalArgumentException("Not enough stock for this movement");
        }
        return new Stock(total, available, borrowed, rented, damaged);
    }
}
