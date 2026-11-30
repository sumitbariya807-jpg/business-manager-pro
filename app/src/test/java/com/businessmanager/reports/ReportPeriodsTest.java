package com.businessmanager.reports;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.time.LocalDate;
import java.time.YearMonth;

public class ReportPeriodsTest {

    private static final LocalDate NOV_17 = LocalDate.of(2026, 11, 17);
    private static final LocalDate FEB_10 = LocalDate.of(2027, 2, 10);

    @Test
    public void indianFinancialYearAprilToMarch() {
        LocalDate[] r = ReportPeriods.range(ReportPeriods.THIS_FY, NOV_17);
        assertEquals(LocalDate.of(2026, 4, 1), r[0]);
        assertEquals(LocalDate.of(2027, 3, 31), r[1]);
        // In February we are still in FY 2026-27
        assertEquals(LocalDate.of(2026, 4, 1), ReportPeriods.range(ReportPeriods.THIS_FY, FEB_10)[0]);
        assertEquals("FY 2026-27", ReportPeriods.label(ReportPeriods.THIS_FY, FEB_10));
        assertEquals("FY 2025-26", ReportPeriods.label(ReportPeriods.LAST_FY, NOV_17));
        assertEquals(LocalDate.of(2026, 3, 31), ReportPeriods.range(ReportPeriods.LAST_FY, NOV_17)[1]);
    }

    @Test
    public void calendarYearAndMonths() {
        assertEquals(LocalDate.of(2026, 1, 1), ReportPeriods.range(ReportPeriods.THIS_YEAR, NOV_17)[0]);
        assertEquals(LocalDate.of(2025, 12, 31), ReportPeriods.range(ReportPeriods.LAST_YEAR, NOV_17)[1]);
        assertEquals(LocalDate.of(2026, 10, 31), ReportPeriods.range(ReportPeriods.LAST_MONTH, NOV_17)[1]);
        assertEquals("Nov 2026", ReportPeriods.label(ReportPeriods.THIS_MONTH, NOV_17));
        assertEquals(LocalDate.of(2027, 1, 1), ReportPeriods.range(ReportPeriods.LAST_MONTH, FEB_10)[0]);
    }

    @Test
    public void chartMonthsStopAtTodayAndMax12() {
        LocalDate[] fy = ReportPeriods.range(ReportPeriods.THIS_FY, NOV_17);
        YearMonth[] m = ReportPeriods.chartMonths(fy[0], fy[1], NOV_17);
        assertEquals(8, m.length); // Apr..Nov
        assertEquals(YearMonth.of(2026, 4), m[0]);
        assertEquals(YearMonth.of(2026, 11), m[7]);

        LocalDate[] all = ReportPeriods.range(ReportPeriods.ALL_TIME, NOV_17);
        YearMonth[] last12 = ReportPeriods.chartMonths(all[0], all[1], NOV_17);
        assertEquals(12, last12.length);
        assertEquals(YearMonth.of(2025, 12), last12[0]);

        LocalDate[] month = ReportPeriods.range(ReportPeriods.THIS_MONTH, NOV_17);
        assertEquals(1, ReportPeriods.chartMonths(month[0], month[1], NOV_17).length);
    }
}
