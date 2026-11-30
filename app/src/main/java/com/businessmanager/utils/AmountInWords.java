package com.businessmanager.utils;

/**
 * Indian-system amount in words, as printed on bills:
 * 3615000 paise -> "Rupees Thirty-Six Thousand One Hundred Fifty Only"
 * 12345678950   -> "Rupees Twelve Crore Thirty-Four Lakh Fifty-Six Thousand Seven Hundred
 *                   Eighty-Nine and Fifty Paise Only"
 */
public final class AmountInWords {

    private static final String[] ONES = {"Zero", "One", "Two", "Three", "Four", "Five", "Six", "Seven",
            "Eight", "Nine", "Ten", "Eleven", "Twelve", "Thirteen", "Fourteen", "Fifteen", "Sixteen",
            "Seventeen", "Eighteen", "Nineteen"};
    private static final String[] TENS = {"", "", "Twenty", "Thirty", "Forty", "Fifty", "Sixty", "Seventy",
            "Eighty", "Ninety"};

    private AmountInWords() {
    }

    public static String rupees(long paise) {
        if (paise < 0) return "Minus " + rupees(-paise);
        long rupees = paise / 100;
        long p = paise % 100;
        StringBuilder sb = new StringBuilder("Rupees ").append(words(rupees));
        if (p > 0) sb.append(" and ").append(words(p)).append(" Paise");
        return sb.append(" Only").toString();
    }

    /** 0..(10^17): Indian grouping — crore, lakh, thousand, hundred. */
    static String words(long n) {
        if (n < 20) return ONES[(int) n];
        StringBuilder sb = new StringBuilder();
        long crore = n / 10_000_000;
        n %= 10_000_000;
        if (crore > 0) sb.append(words(crore)).append(" Crore");
        long lakh = n / 100_000;
        n %= 100_000;
        if (lakh > 0) append(sb, below100(lakh) + " Lakh");
        long thousand = n / 1000;
        n %= 1000;
        if (thousand > 0) append(sb, below100(thousand) + " Thousand");
        long hundred = n / 100;
        n %= 100;
        if (hundred > 0) append(sb, ONES[(int) hundred] + " Hundred");
        if (n > 0) append(sb, below100(n));
        return sb.toString();
    }

    private static String below100(long n) {
        if (n < 20) return ONES[(int) n];
        String t = TENS[(int) (n / 10)];
        return n % 10 == 0 ? t : t + "-" + ONES[(int) (n % 10)];
    }

    private static void append(StringBuilder sb, String s) {
        if (sb.length() > 0) sb.append(' ');
        sb.append(s);
    }
}
