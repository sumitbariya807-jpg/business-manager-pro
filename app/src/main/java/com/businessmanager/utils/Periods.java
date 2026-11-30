package com.businessmanager.utils;

import java.time.LocalDate;

/** The period filter used by list screens: This month, Last month, This FY, This year, All time. */
public final class Periods {

    public static final int THIS_MONTH = 0, LAST_MONTH = 1, FINANCIAL_YEAR = 2, CALENDAR_YEAR = 3, ALL_TIME = 4;
    public static final String[] LABELS = {"This month", "Last month", "This FY", "This year", "All time"};

    /** Epoch-day bounds wide enough for "all time". */
    public static final long MIN_DAY = -100_000L, MAX_DAY = 1_000_000L;

    private Periods() {
    }

    /** @return {fromEpochDay, toEpochDay} inclusive */
    public static long[] range(int index, LocalDate today) {
        DateRange r;
        switch (index) {
            case THIS_MONTH: r = DateRangeUtils.thisMonth(today); break;
            case LAST_MONTH: r = DateRangeUtils.lastMonth(today); break;
            case FINANCIAL_YEAR: r = DateRangeUtils.thisFinancialYear(today); break;
            case CALENDAR_YEAR: r = DateRangeUtils.thisCalendarYear(today); break;
            default: return new long[]{MIN_DAY, MAX_DAY};
        }
        return new long[]{r.startEpochDay(), r.endEpochDay()};
    }
}
