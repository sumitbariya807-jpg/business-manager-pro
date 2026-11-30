package com.businessmanager.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import com.businessmanager.data.entity.TransportType;

import org.junit.Test;

public class QuantityAndWordsTest {

    @Test
    public void quantities() {
        assertEquals(2_500, QuantityUtils.parseMilli("2.5"));
        assertEquals(500_000, QuantityUtils.parseMilli("500"));
        assertEquals(2_000_000, QuantityUtils.parseMilli("2,000"));
        assertEquals(125, QuantityUtils.parseMilli(".125"));
        assertThrows(NumberFormatException.class, () -> QuantityUtils.parseMilli("1.2345"));
        assertThrows(NumberFormatException.class, () -> QuantityUtils.parseMilli("abc"));
        assertThrows(NumberFormatException.class, () -> QuantityUtils.parseMilli(""));
        assertEquals("2.5", QuantityUtils.formatMilli(2_500));
        assertEquals("500", QuantityUtils.formatMilli(500_000));
        assertEquals("1.25", QuantityUtils.formatMilli(1_250));
        assertEquals("2,000", QuantityUtils.formatMilliGrouped(2_000_000));
        assertEquals("1,00,000.5", QuantityUtils.formatMilliGrouped(100_000_500));
    }

    @Test
    public void percentages() {
        assertEquals(1800, QuantityUtils.parsePercentBp("18"));
        assertEquals(250, QuantityUtils.parsePercentBp("2.5"));
        assertEquals(0, QuantityUtils.parsePercentBp(""));
        assertThrows(NumberFormatException.class, () -> QuantityUtils.parsePercentBp("101"));
        assertEquals("18", QuantityUtils.formatPercentBp(1800));
        assertEquals("2.5", QuantityUtils.formatPercentBp(250));
        assertEquals("18.25", QuantityUtils.formatPercentBp(1825));
    }

    @Test
    public void transport() {
        assertEquals(300_000, TransportCalc.total(TransportType.ONE_WAY, 300_000));
        assertEquals(600_000, TransportCalc.total(TransportType.BOTH_WAYS, 300_000));
        assertEquals(450_000, TransportCalc.total(TransportType.CUSTOM, 450_000));
        assertEquals(0, TransportCalc.total(TransportType.NONE, 450_000));
        assertEquals(300_000, TransportCalc.entered(TransportType.BOTH_WAYS, 600_000));
    }

    @Test
    public void amountInWords() {
        assertEquals("Rupees Thirty-Six Thousand One Hundred Fifty Only", AmountInWords.rupees(3_615_000));
        assertEquals("Rupees Fifty-One Thousand One Hundred Fifty Only", AmountInWords.rupees(5_115_000));
        assertEquals("Rupees Zero Only", AmountInWords.rupees(0));
        assertEquals("Rupees One Lakh Only", AmountInWords.rupees(10_000_000));
        assertEquals("Rupees Twelve Crore Thirty-Four Lakh Fifty-Six Thousand Seven Hundred Eighty-Nine and Fifty Paise Only",
                AmountInWords.rupees(12_345_678_950L));
        assertEquals("Rupees Two Hundred Five and Five Paise Only", AmountInWords.rupees(20_505));
    }
}
