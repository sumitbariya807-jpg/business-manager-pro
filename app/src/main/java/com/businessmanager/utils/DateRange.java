package com.businessmanager.utils;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Objects;

/**
 * An inclusive range of calendar days, e.g. 1 Apr 2026 .. 31 Mar 2027.
 *
 * For database queries use {@link #startMillis()} (inclusive) and
 * {@link #endMillisExclusive()} (start of the day AFTER {@code end}) so that
 * records saved at 11:59 PM on the last day are still included.
 */
public final class DateRange {

    private static final DateTimeFormatter DISPLAY =
            DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH);

    private final LocalDate start;
    private final LocalDate end;
    private final String label;

    public DateRange(LocalDate start, LocalDate end, String label) {
        Objects.requireNonNull(start, "start");
        Objects.requireNonNull(end, "end");
        if (end.isBefore(start)) {
            throw new IllegalArgumentException("End date is before start date");
        }
        this.start = start;
        this.end = end;
        this.label = label;
    }

    public LocalDate getStart() {
        return start;
    }

    public LocalDate getEnd() {
        return end;
    }

    public String getLabel() {
        return label;
    }

    public long startMillis() {
        return startMillis(ZoneId.systemDefault());
    }

    public long startMillis(ZoneId zone) {
        return start.atStartOfDay(zone).toInstant().toEpochMilli();
    }

    public long endMillisExclusive() {
        return endMillisExclusive(ZoneId.systemDefault());
    }

    public long endMillisExclusive(ZoneId zone) {
        return end.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli();
    }

    /** First day as epoch day (how dates are stored in the database). */
    public long startEpochDay() {
        return start.toEpochDay();
    }

    /** Last day as epoch day, INCLUSIVE. Use with SQL "BETWEEN :start AND :end". */
    public long endEpochDay() {
        return end.toEpochDay();
    }

    public boolean contains(LocalDate date) {
        return !date.isBefore(start) && !date.isAfter(end);
    }

    public boolean containsMillis(long epochMillis, ZoneId zone) {
        return contains(Instant.ofEpochMilli(epochMillis).atZone(zone).toLocalDate());
    }

    /** e.g. "01 Nov 2026 – 30 Nov 2026" */
    public String describeDates() {
        if (start.equals(end)) {
            return start.format(DISPLAY);
        }
        return start.format(DISPLAY) + " – " + end.format(DISPLAY);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof DateRange)) return false;
        DateRange that = (DateRange) o;
        return start.equals(that.start) && end.equals(that.end);
    }

    @Override
    public int hashCode() {
        return Objects.hash(start, end);
    }

    @Override
    public String toString() {
        return label + " (" + describeDates() + ")";
    }
}
