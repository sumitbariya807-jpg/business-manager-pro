package com.businessmanager.utils;

import java.util.List;

/**
 * The ONE place where quotation / invoice totals are calculated.
 *
 *   Item Amount  = Quantity x Rate                      (rounded to the paisa)
 *   Subtotal     = regular items + SELECTED optional upgrades
 *   Taxable      = Subtotal - Discount
 *   Tax          = Taxable x Tax% (rounded half-up to the paisa)
 *   Grand Total  = Taxable + Tax + Transport + Additional Charges
 *
 * Assumption (shown in reports): tax is charged on the item value after discount;
 * transport and additional charges are added after tax.
 * Optional upgrades that are NOT selected are totalled separately and never included.
 */
public final class BillCalculator {

    private BillCalculator() {
    }

    /** Minimal view of an item row, so this class has no Android/Room dependency. */
    public interface Line {
        long quantityMilli();

        long ratePaise();

        boolean isOptional();

        boolean isSelected();

        /** Rental days; amount = quantity × rate × days. */
        default int days() {
            return 1;
        }
    }

    public static final class SimpleLine implements Line {
        private final long quantityMilli;
        private final long ratePaise;
        private final boolean optional;
        private final boolean selected;
        private final int days;

        public SimpleLine(long quantityMilli, long ratePaise, boolean optional, boolean selected) {
            this(quantityMilli, ratePaise, optional, selected, 1);
        }

        public SimpleLine(long quantityMilli, long ratePaise, boolean optional, boolean selected, int days) {
            this.quantityMilli = quantityMilli;
            this.ratePaise = ratePaise;
            this.optional = optional;
            this.selected = selected;
            this.days = days;
        }

        public static SimpleLine regular(long quantityMilli, long ratePaise) {
            return new SimpleLine(quantityMilli, ratePaise, false, false);
        }

        @Override public long quantityMilli() { return quantityMilli; }
        @Override public long ratePaise() { return ratePaise; }
        @Override public boolean isOptional() { return optional; }
        @Override public boolean isSelected() { return selected; }
        @Override public int days() { return days; }
    }

    public static final class Totals {
        public final long subtotalPaise;
        public final long discountPaise;
        public final long taxablePaise;
        public final long taxPaise;
        public final long transportPaise;
        public final long additionalPaise;
        public final long grandTotalPaise;
        public final long optionalUnselectedPaise;

        Totals(long subtotal, long discount, long taxable, long tax, long transport,
               long additional, long grand, long optionalUnselected) {
            this.subtotalPaise = subtotal;
            this.discountPaise = discount;
            this.taxablePaise = taxable;
            this.taxPaise = tax;
            this.transportPaise = transport;
            this.additionalPaise = additional;
            this.grandTotalPaise = grand;
            this.optionalUnselectedPaise = optionalUnselected;
        }
    }

    public static long lineAmount(Line line) {
        if (line.quantityMilli() < 0 || line.ratePaise() < 0) {
            throw new IllegalArgumentException("Quantity and rate cannot be negative");
        }
        return amount(line.quantityMilli(), line.ratePaise(), line.days());
    }

    /** quantity × rate × days, rounded to the paisa (days below 1 count as 1). */
    public static long amount(long quantityMilli, long ratePaise, int days) {
        return Math.multiplyExact(MoneyUtils.multiplyQuantity(quantityMilli, ratePaise), (long) Math.max(1, days));
    }

    /**
     * @param taxRateBp tax rate in basis points (1800 = 18%)
     * @throws IllegalArgumentException for negative values or a discount larger than the subtotal
     */
    public static Totals calculate(List<? extends Line> lines, long discountPaise, int taxRateBp,
                                   long transportPaise, long additionalPaise) {
        if (discountPaise < 0 || taxRateBp < 0 || transportPaise < 0 || additionalPaise < 0) {
            throw new IllegalArgumentException("Discount, tax, transport and charges cannot be negative");
        }
        if (taxRateBp > 10_000) {
            throw new IllegalArgumentException("Tax rate cannot exceed 100%");
        }
        long subtotal = 0;
        long optionalUnselected = 0;
        for (Line line : lines) {
            long amount = lineAmount(line);
            if (line.isOptional() && !line.isSelected()) {
                optionalUnselected = Math.addExact(optionalUnselected, amount);
            } else {
                subtotal = Math.addExact(subtotal, amount);
            }
        }
        if (discountPaise > subtotal) {
            throw new IllegalArgumentException("Discount cannot be more than the subtotal");
        }
        long taxable = subtotal - discountPaise;
        long tax = percentOf(taxable, taxRateBp);
        long grand = Math.addExact(Math.addExact(Math.addExact(taxable, tax), transportPaise), additionalPaise);
        return new Totals(subtotal, discountPaise, taxable, tax, transportPaise, additionalPaise,
                grand, optionalUnselected);
    }

    /** amount x bp / 10000, rounded half-up. Exact integer maths. */
    public static long percentOf(long amountPaise, int basisPoints) {
        long product = Math.multiplyExact(amountPaise, (long) basisPoints);
        long q = product / 10_000;
        long r = product % 10_000;
        if (Math.abs(r) >= 5_000) {
            q += product > 0 ? 1 : -1;
        }
        return q;
    }
}
