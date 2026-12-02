package com.businessmanager.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import com.businessmanager.utils.BillCalculator.SimpleLine;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

public class BillCalculatorTest {

    /** Milan Tower items from the brief, with the Rs. 15,000 circular lighting upgrade. */
    private static List<SimpleLine> milanTower(boolean upgradeSelected) {
        List<SimpleLine> lines = new ArrayList<>(Arrays.asList(
                SimpleLine.regular(500_000, 1_000),     // Kitchen setup 500 sq.ft x Rs.10
                SimpleLine.regular(5_000, 20_000),      // Fans
                SimpleLine.regular(50_000, 1_500),      // Chairs
                SimpleLine.regular(4_000, 200_000),     // Coolers
                SimpleLine.regular(15_000, 20_000),     // LED lights
                SimpleLine.regular(2_000_000, 400),     // Carpet
                SimpleLine.regular(12_000, 20_000),     // Tables
                SimpleLine.regular(20_000, 25_000),     // Ceiling lighting
                SimpleLine.regular(1_000, 300_000)));   // Transport both ways (1 lot)
        lines.add(new SimpleLine(1_000, 1_500_000, true, upgradeSelected)); // OPTIONAL UPGRADE
        return lines;
    }

    @Test
    public void milanTowerWithoutUpgrade() {
        BillCalculator.Totals t = BillCalculator.calculate(milanTower(false), 0, 0, 0, 0);
        assertEquals(3_615_000, t.subtotalPaise);
        assertEquals(3_615_000, t.grandTotalPaise);
        assertEquals(1_500_000, t.optionalUnselectedPaise);
    }

    @Test
    public void milanTowerWithUpgradeSelected() {
        BillCalculator.Totals t = BillCalculator.calculate(milanTower(true), 0, 0, 0, 0);
        assertEquals(5_115_000, t.grandTotalPaise);
        assertEquals(0, t.optionalUnselectedPaise);
    }

    @Test
    public void discountTaxTransportAndCharges() {
        // Subtotal 10,000 - discount 1,000 = 9,000; 18% GST = 1,620; + transport 1,500 + extra 500
        List<SimpleLine> lines = Collections.singletonList(SimpleLine.regular(10_000, 100_000));
        BillCalculator.Totals t = BillCalculator.calculate(lines, 100_000, 1800, 150_000, 50_000);
        assertEquals(1_000_000, t.subtotalPaise);
        assertEquals(900_000, t.taxablePaise);
        assertEquals(162_000, t.taxPaise);
        assertEquals(1_262_000, t.grandTotalPaise);
    }

    @Test
    public void taxRoundsHalfUp() {
        assertEquals(1, BillCalculator.percentOf(5, 1000));   // 0.5 paise -> 1
        assertEquals(0, BillCalculator.percentOf(4, 1000));   // 0.4 paise -> 0
        assertEquals(18, BillCalculator.percentOf(100, 1800));
    }

    @Test
    public void rejectsInvalidInput() {
        List<SimpleLine> lines = Collections.singletonList(SimpleLine.regular(1_000, 100));
        assertThrows(IllegalArgumentException.class, () -> BillCalculator.calculate(lines, 200, 0, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> BillCalculator.calculate(lines, -1, 0, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> BillCalculator.calculate(lines, 0, 10_001, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> BillCalculator.calculate(
                Collections.singletonList(SimpleLine.regular(-1, 100)), 0, 0, 0, 0));
    }

    @Test
    public void rentalDaysMultiplyTheLine() {
        // 50 chairs × Rs. 12 per day × 3 days = Rs. 1,800
        org.junit.Assert.assertEquals(180_000, BillCalculator.amount(50_000, 1_200, 3));
        // 1 day (or a bad 0) is the plain qty × rate
        org.junit.Assert.assertEquals(60_000, BillCalculator.amount(50_000, 1_200, 1));
        org.junit.Assert.assertEquals(60_000, BillCalculator.amount(50_000, 1_200, 0));
        // 2.5 pcs × Rs. 10.01 = 25.025 -> 25.03 per day, × 2 days = 50.06
        org.junit.Assert.assertEquals(5_006, BillCalculator.amount(2_500, 1_001, 2));
    }

    @Test
    public void totalsIncludeDays() {
        java.util.List<BillCalculator.Line> lines = java.util.Arrays.asList(
                new BillCalculator.SimpleLine(100_000, 1_500, false, false, 2),   // 100 chairs × 15 × 2 days = 3,000
                BillCalculator.SimpleLine.regular(1_000, 500_000),             // mandap lot 5,000
                new BillCalculator.SimpleLine(10_000, 20_000, true, false, 3));   // optional, not selected
        BillCalculator.Totals t = BillCalculator.calculate(lines, 0, 0, 0, 0);
        org.junit.Assert.assertEquals(800_000, t.subtotalPaise);
        org.junit.Assert.assertEquals(600_000, t.optionalUnselectedPaise); // 10 × 200 × 3 days
    }
}
