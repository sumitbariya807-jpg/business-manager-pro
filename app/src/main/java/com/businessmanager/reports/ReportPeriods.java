package com.businessmanager.reports;

import com.businessmanager.utils.DateRangeUtils;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Report periods. Indian financial year runs 1 April – 31 March.
 * Pure Java (unit-tested).
 */
public final class ReportPeriods {

    public static final int THIS_FY = 0, LAST_FY = 1, THIS_YEAR = 2, LAST_YEAR = 3, THIS_MONTH = 4, LAST_MONTH = 5, ALL_TIME = 6;
    public static final int COUNT = 7;

    /** Before any real data; "all time" starts here. */
    public static final LocalDate EARLIEST = LocalDate.of(2000, 1, 1);

    private static final DateTimeFormatter MONTH_YEAR = DateTimeFormatter.ofPattern("MMM yyyy", Locale.ENGLISH);

    private ReportPeriods() {
    }

    /** @return {start, end} inclusive. */
    public static LocalDate[] range(int option, LocalDate today) {
        int fy = DateRangeUtils.financialYearStartYear(today);
        switch (option) {
            case THIS_FY: return new LocalDate[]{LocalDate.of(fy, 4, 1), LocalDate.of(fy + 1, 3, 31)};
            case LAST_FY: return new LocalDate[]{LocalDate.of(fy - 1, 4, 1), LocalDate.of(fy, 3, 31)};
            case THIS_YEAR: return new LocalDate[]{LocalDate.of(today.getYear(), 1, 1), LocalDate.of(today.getYear(), 12, 31)};
            case LAST_YEAR: return new LocalDate[]{LocalDate.of(today.getYear() - 1, 1, 1), LocalDate.of(today.getYear() - 1, 12, 31)};
            case THIS_MONTH: {
                YearMonth m = YearMonth.from(today);
                return new LocalDate[]{m.atDay(1), m.atEndOfMonth()};
            }
            case LAST_MONTH: {
                YearMonth m = YearMonth.from(today).minusMonths(1);
                return new LocalDate[]{m.atDay(1), m.atEndOfMonth()};
            }
            default: return new LocalDate[]{EARLIEST, today};
        }
    }

    public static String label(int option, LocalDate today) {
        int fy = DateRangeUtils.financialYearStartYear(today);
        switch (option) {
            case THIS_FY: return "FY " + DateRangeUtils.financialYearLabel(fy);
            case LAST_FY: return "FY " + DateRangeUtils.financialYearLabel(fy - 1);
            case THIS_YEAR: return String.valueOf(today.getYear());
            case LAST_YEAR: return String.valueOf(today.getYear() - 1);
            case THIS_MONTH: return YearMonth.from(today).format(MONTH_YEAR);
            case LAST_MONTH: return YearMonth.from(today).minusMonths(1).format(MONTH_YEAR);
            default: return "All time";
        }
    }

    /**
     * Months shown in the monthly chart: every month of the period, but at most the last 12
     * (and never months after today's month).
     */
    public static YearMonth[] chartMonths(LocalDate start, LocalDate end, LocalDate today) {
        YearMonth last = YearMonth.from(end.isAfter(today) ? today : end);
        YearMonth first = YearMonth.from(start);
        if (first.isAfter(last)) first = last;
        if (first.plusMonths(11).isBefore(last)) first = last.minusMonths(11);
        int n = (int) (last.getYear() * 12L + last.getMonthValue() - first.getYear() * 12L - first.getMonthValue()) + 1;
        YearMonth[] out = new YearMonth[n];
        for (int i = 0; i < n; i++) out[i] = first.plusMonths(i);
        return out;
    }
}
