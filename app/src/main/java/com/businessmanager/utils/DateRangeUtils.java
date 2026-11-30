package com.businessmanager.utils;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.Month;
import java.time.YearMonth;
import java.time.temporal.TemporalAdjusters;

/**
 * Builds the dashboard / report date filters.
 * Every method takes "today" as a parameter so it can be unit-tested with fixed dates.
 */
public final class DateRangeUtils {

    /** Indian financial year starts on 1 April. */
    public static final Month FINANCIAL_YEAR_START = Month.APRIL;

    private DateRangeUtils() {
    }

    public static DateRange today(LocalDate today) {
        return new DateRange(today, today, "Today");
    }

    /** Monday to Sunday of the current week. */
    public static DateRange thisWeek(LocalDate today) {
        LocalDate monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        return new DateRange(monday, monday.plusDays(6), "This Week");
    }

    public static DateRange thisMonth(LocalDate today) {
        YearMonth ym = YearMonth.from(today);
        return new DateRange(ym.atDay(1), ym.atEndOfMonth(), "This Month");
    }

    public static DateRange lastMonth(LocalDate today) {
        YearMonth ym = YearMonth.from(today).minusMonths(1);
        return new DateRange(ym.atDay(1), ym.atEndOfMonth(), "Last Month");
    }

    /**
     * Indian financial year containing {@code today}.
     * 16 Nov 2026 -> FY 2026-27 (1 Apr 2026 .. 31 Mar 2027).
     * 15 Feb 2027 -> FY 2026-27 as well.
     */
    public static DateRange thisFinancialYear(LocalDate today) {
        int startYear = financialYearStartYear(today);
        return financialYear(startYear);
    }

    /** FY starting 1 April of {@code startYear}. */
    public static DateRange financialYear(int startYear) {
        LocalDate start = LocalDate.of(startYear, FINANCIAL_YEAR_START, 1);
        LocalDate end = start.plusYears(1).minusDays(1);
        return new DateRange(start, end, "FY " + financialYearLabel(startYear));
    }

    public static int financialYearStartYear(LocalDate date) {
        return date.getMonthValue() >= FINANCIAL_YEAR_START.getValue()
                ? date.getYear()
                : date.getYear() - 1;
    }

    /** 2026 -> "2026-27" */
    public static String financialYearLabel(int startYear) {
        int endTwoDigits = (startYear + 1) % 100;
        return startYear + "-" + (endTwoDigits < 10 ? "0" + endTwoDigits : String.valueOf(endTwoDigits));
    }

    public static DateRange thisCalendarYear(LocalDate today) {
        return calendarYear(today.getYear());
    }

    public static DateRange calendarYear(int year) {
        return new DateRange(LocalDate.of(year, 1, 1), LocalDate.of(year, 12, 31), "Year " + year);
    }

    public static DateRange custom(LocalDate start, LocalDate end) {
        return new DateRange(start, end, "Custom Range");
    }
}
