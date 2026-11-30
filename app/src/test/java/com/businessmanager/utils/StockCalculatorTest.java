package com.businessmanager.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import com.businessmanager.data.entity.InventoryTxnType;
import com.businessmanager.utils.StockCalculator.Stock;

import org.junit.Test;

public class StockCalculatorTest {

    private static final Stock HUNDRED_CHAIRS = new Stock(100_000, 100_000, 0, 0, 0);

    @Test
    public void rentReturnDamageRepair() {
        Stock s = StockCalculator.apply(HUNDRED_CHAIRS, InventoryTxnType.RENT_OUT, 50_000);
        assertEquals(50_000, s.available);
        assertEquals(50_000, s.rented);
        s = StockCalculator.apply(s, InventoryTxnType.RETURN_FROM_RENT, 45_000);
        assertEquals(95_000, s.available);
        assertEquals(5_000, s.rented);
        s = StockCalculator.apply(s, InventoryTxnType.MARK_DAMAGED, 3_000);
        assertEquals(92_000, s.available);
        assertEquals(3_000, s.damaged);
        s = StockCalculator.apply(s, InventoryTxnType.REPAIRED, 3_000);
        assertEquals(95_000, s.available);
        assertEquals(100_000, s.total);
    }

    @Test
    public void purchaseBorrowAndAdjust() {
        Stock s = StockCalculator.apply(HUNDRED_CHAIRS, InventoryTxnType.PURCHASE, 20_000);
        assertEquals(120_000, s.total);
        s = StockCalculator.apply(s, InventoryTxnType.BORROW_IN, 10_000);
        assertEquals(130_000, s.available);
        assertEquals(120_000, s.total); // borrowed items are not yours
        s = StockCalculator.apply(s, InventoryTxnType.ADJUSTMENT, -20_000);
        assertEquals(100_000, s.total);
    }

    @Test
    public void neverGoesNegative() {
        assertThrows(IllegalArgumentException.class,
                () -> StockCalculator.apply(HUNDRED_CHAIRS, InventoryTxnType.RENT_OUT, 100_001));
        assertThrows(IllegalArgumentException.class,
                () -> StockCalculator.apply(HUNDRED_CHAIRS, InventoryTxnType.RETURN_FROM_RENT, 1));
        assertThrows(IllegalArgumentException.class,
                () -> StockCalculator.apply(HUNDRED_CHAIRS, InventoryTxnType.RENT_OUT, 0));
    }
}
