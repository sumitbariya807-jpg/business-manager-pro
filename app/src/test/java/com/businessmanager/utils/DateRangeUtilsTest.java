package com.businessmanager.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.time.LocalDate;
import java.time.ZoneId;

import org.junit.Test;

public class DateRangeUtilsTest {

    private static final LocalDate MON_16_NOV_2026 = LocalDate.of(2026, 11, 16);

    @Test
    public void financialYearAprilToMarch() {
        DateRange fy = DateRangeUtils.thisFinancialYear(MON_16_NOV_2026);
        assertEquals(LocalDate.of(2026, 4, 1), fy.getStart());
        assertEquals(LocalDate.of(2027, 3, 31), fy.getEnd());
        assertEquals("FY 2026-27", fy.getLabel());

        DateRange febFy = DateRangeUtils.thisFinancialYear(LocalDate.of(2027, 2, 15));
        assertEquals(LocalDate.of(2026, 4, 1), febFy.getStart());

        DateRange april1 = DateRangeUtils.thisFinancialYear(LocalDate.of(2027, 4, 1));
        assertEquals(LocalDate.of(2027, 4, 1), april1.getStart());
        assertEquals("FY 2099-00", DateRangeUtils.financialYear(2099).getLabel());
    }

    @Test
    public void monthAndWeekRanges() {
        DateRange month = DateRangeUtils.thisMonth(MON_16_NOV_2026);
        assertEquals(LocalDate.of(2026, 11, 1), month.getStart());
        assertEquals(LocalDate.of(2026, 11, 30), month.getEnd());

        DateRange last = DateRangeUtils.lastMonth(LocalDate.of(2027, 1, 10));
        assertEquals(LocalDate.of(2026, 12, 1), last.getStart());
        assertEquals(LocalDate.of(2026, 12, 31), last.getEnd());

        DateRange week = DateRangeUtils.thisWeek(LocalDate.of(2026, 11, 22)); // Sunday
        assertEquals(LocalDate.of(2026, 11, 16), week.getStart());
        assertEquals(LocalDate.of(2026, 11, 22), week.getEnd());

        DateRange cy = DateRangeUtils.thisCalendarYear(MON_16_NOV_2026);
        assertEquals(LocalDate.of(2026, 1, 1), cy.getStart());
        assertEquals(LocalDate.of(2026, 12, 31), cy.getEnd());
    }

    @Test
    public void endOfDayRecordsAreIncluded() {
        ZoneId ist = ZoneId.of("Asia/Kolkata");
        DateRange today = DateRangeUtils.today(MON_16_NOV_2026);
        long lastMinute = MON_16_NOV_2026.atTime(23, 59, 59).atZone(ist).toInstant().toEpochMilli();
        assertTrue(lastMinute >= today.startMillis(ist));
        assertTrue(lastMinute < today.endMillisExclusive(ist));
        assertTrue(today.containsMillis(lastMinute, ist));
        assertFalse(today.contains(MON_16_NOV_2026.plusDays(1)));
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsBackwardsRange() {
        DateRangeUtils.custom(LocalDate.of(2026, 11, 30), LocalDate.of(2026, 11, 1));
    }
}
