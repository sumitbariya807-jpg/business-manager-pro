package com.businessmanager.utils;

/**
 * All money in this app is stored as a whole number of PAISE in a {@code long}.
 * Rs. 1 = 100 paise. Rs. 36,150.00 is stored as 3_615_000.
 *
 * Never use float/double for money: 0.1 + 0.2 != 0.3 in floating point,
 * and those tiny errors add up across hundreds of invoices.
 */
public final class MoneyUtils {

    public static final String CURRENCY_PREFIX = "Rs. ";

    private MoneyUtils() {
    }

    /** Rupees (whole) to paise. Throws if the result would overflow. */
    public static long rupeesToPaise(long rupees) {
        return Math.multiplyExact(rupees, 100L);
    }

    /**
     * Parses user input such as "36150", "36,150.5" or "Rs. 1,234.56" into paise.
     * More than two decimal places is rejected rather than silently rounded.
     *
     * @throws NumberFormatException when the text is not a valid amount
     */
    public static long parseToPaise(String input) {
        if (input == null) {
            throw new NumberFormatException("Amount is empty");
        }
        String s = input.trim();
        if (s.regionMatches(true, 0, "Rs.", 0, 3)) {
            s = s.substring(3);
        } else if (s.startsWith("₹")) {
            s = s.substring(1);
        }
        s = s.replace(",", "").replace(" ", "");
        if (s.isEmpty()) {
            throw new NumberFormatException("Amount is empty");
        }
        boolean negative = false;
        if (s.startsWith("-")) {
            negative = true;
            s = s.substring(1);
        }
        String rupeePart;
        String paisePart;
        int dot = s.indexOf('.');
        if (dot >= 0) {
            rupeePart = s.substring(0, dot);
            paisePart = s.substring(dot + 1);
            if (paisePart.indexOf('.') >= 0) {
                throw new NumberFormatException("Invalid amount: " + input);
            }
        } else {
            rupeePart = s;
            paisePart = "";
        }
        if (rupeePart.isEmpty()) {
            rupeePart = "0";
        }
        if (paisePart.length() > 2) {
            throw new NumberFormatException("Use at most 2 decimal places: " + input);
        }
        if (!rupeePart.chars().allMatch(Character::isDigit)
                || !paisePart.chars().allMatch(Character::isDigit)) {
            throw new NumberFormatException("Invalid amount: " + input);
        }
        while (paisePart.length() < 2) {
            paisePart = paisePart + "0";
        }
        long rupees = Long.parseLong(rupeePart);
        long paise = Math.addExact(Math.multiplyExact(rupees, 100L), Long.parseLong(paisePart));
        return negative ? -paise : paise;
    }

    /**
     * Formats paise as Indian currency with lakh/crore grouping:
     * 3615000 -> "Rs. 36,150.00", 1234567890 -> "Rs. 1,23,45,678.90".
     */
    public static String format(long paise) {
        return CURRENCY_PREFIX + formatPlain(paise);
    }

    /** Same as {@link #format(long)} without the "Rs. " prefix. */
    public static String formatPlain(long paise) {
        boolean negative = paise < 0;
        // Work with the magnitude as an unsigned-safe value.
        long abs = negative ? -paise : paise;
        if (abs < 0) { // Long.MIN_VALUE cannot be negated
            throw new ArithmeticException("Amount out of range");
        }
        long rupees = abs / 100;
        long fraction = abs % 100;
        String grouped = groupIndian(Long.toString(rupees));
        String result = grouped + "." + (fraction < 10 ? "0" + fraction : Long.toString(fraction));
        return negative ? "-" + result : result;
    }

    /** Indian grouping: last 3 digits, then groups of 2 (12,34,56,789). */
    static String groupIndian(String digits) {
        int len = digits.length();
        if (len <= 3) {
            return digits;
        }
        String lastThree = digits.substring(len - 3);
        String rest = digits.substring(0, len - 3);
        StringBuilder sb = new StringBuilder();
        int firstGroup = rest.length() % 2;
        if (firstGroup > 0) {
            sb.append(rest, 0, firstGroup);
        }
        for (int i = firstGroup; i < rest.length(); i += 2) {
            if (sb.length() > 0) {
                sb.append(',');
            }
            sb.append(rest, i, i + 2);
        }
        return sb.append(',').append(lastThree).toString();
    }

    /**
     * Quantity x rate, where quantity is stored in thousandths (3 decimals, e.g. 2.5 kg = 2500)
     * and rate is in paise. Result is rounded half-up to the nearest paisa.
     */
    public static long multiplyQuantity(long quantityMilli, long ratePaise) {
        long product = Math.multiplyExact(quantityMilli, ratePaise);
        long q = product / 1000;
        long r = product % 1000;
        if (Math.abs(r) >= 500) {
            q += product > 0 ? 1 : -1;
        }
        return q;
    }
}
