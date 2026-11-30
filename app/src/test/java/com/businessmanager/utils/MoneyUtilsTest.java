package com.businessmanager.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import org.junit.Test;

public class MoneyUtilsTest {

    @Test
    public void formatsIndianGrouping() {
        assertEquals("Rs. 0.00", MoneyUtils.format(0));
        assertEquals("Rs. 5.07", MoneyUtils.format(507));
        assertEquals("Rs. 999.00", MoneyUtils.format(99_900));
        assertEquals("Rs. 1,000.00", MoneyUtils.format(100_000));
        assertEquals("Rs. 36,150.00", MoneyUtils.format(3_615_000));
        assertEquals("Rs. 1,00,000.00", MoneyUtils.format(10_000_000));
        assertEquals("Rs. 12,34,56,789.50", MoneyUtils.format(12_345_678_950L));
        assertEquals("Rs. -20,000.00", MoneyUtils.format(-2_000_000));
    }

    @Test
    public void parsesUserInput() {
        assertEquals(3_615_000, MoneyUtils.parseToPaise("36150"));
        assertEquals(3_615_050, MoneyUtils.parseToPaise("36,150.5"));
        assertEquals(123_456, MoneyUtils.parseToPaise("Rs. 1,234.56"));
        assertEquals(50, MoneyUtils.parseToPaise(".5"));
        assertEquals(-1_000, MoneyUtils.parseToPaise("-10"));
        assertThrows(NumberFormatException.class, () -> MoneyUtils.parseToPaise(""));
        assertThrows(NumberFormatException.class, () -> MoneyUtils.parseToPaise("12.345"));
        assertThrows(NumberFormatException.class, () -> MoneyUtils.parseToPaise("1.2.3"));
        assertThrows(NumberFormatException.class, () -> MoneyUtils.parseToPaise("abc"));
    }

    @Test
    public void quantityTimesRateRoundsToPaisa() {
        // 2.5 kg x Rs. 10.33 = Rs. 25.825 -> Rs. 25.83
        assertEquals(2_583, MoneyUtils.multiplyQuantity(2_500, 1_033));
        // 500 sq. ft. x Rs. 10 = Rs. 5,000
        assertEquals(500_000, MoneyUtils.multiplyQuantity(500_000, 1_000));
    }

    /** The real-world test data from the project brief. */
    @Test
    public void milanTowerQuotationTotalIs36150() {
        long[][] rows = {          // {quantity in thousandths, rate in paise}
                {500_000, 1_000},      // Kitchen setup 500 sq.ft x Rs.10
                {5_000, 20_000},       // Fans 5 x Rs.200
                {50_000, 1_500},       // Chairs 50 x Rs.15
                {4_000, 200_000},      // Coolers 4 x Rs.2,000
                {15_000, 20_000},      // LED lights 15 x Rs.200
                {2_000_000, 400},      // Carpet 2,000 sq.ft x Rs.4
                {12_000, 20_000},      // Tables 12 x Rs.200
                {20_000, 25_000},      // Ceiling lighting 20 series x Rs.250
                {1_000, 300_000},      // Transport both ways 1 lot x Rs.3,000
        };
        long total = 0;
        for (long[] r : rows) {
            total += MoneyUtils.multiplyQuantity(r[0], r[1]);
        }
        assertEquals("Rs. 36,150.00", MoneyUtils.format(total));

        long optionalUpgrade = MoneyUtils.rupeesToPaise(15_000);
        assertEquals("Rs. 51,150.00", MoneyUtils.format(total + optionalUpgrade));
    }
}
