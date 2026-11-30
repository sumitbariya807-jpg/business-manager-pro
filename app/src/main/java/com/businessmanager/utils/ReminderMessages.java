package com.businessmanager.utils;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Text for payment reminders: Android notifications and WhatsApp messages.
 * WhatsApp messages are only ever opened in WhatsApp for the user to review and send.
 */
public final class ReminderMessages {

    private static final DateTimeFormatter LONG_DATE = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ENGLISH);

    private ReminderMessages() {
    }

    public static String longDate(long epochDay) {
        return LocalDate.ofEpochDay(epochDay).format(LONG_DATE);
    }

    /**
     * Notification text, e.g. "Payment Reminder: Milan Tower has Rs. 20,000.00 pending.
     * Invoice INV-2026-001 was due on 15 November 2026."
     */
    public static String notification(String customer, long balancePaise, String invoiceNumber,
                                       long dueEpochDay, long todayEpochDay) {
        String amount = MoneyUtils.format(balancePaise);
        if (dueEpochDay > todayEpochDay) {
            long days = dueEpochDay - todayEpochDay;
            return "Payment Reminder: " + customer + " has " + amount + " pending. Invoice " + invoiceNumber
                    + " is due on " + longDate(dueEpochDay) + " (in " + days + (days == 1 ? " day)." : " days).");
        }
        if (dueEpochDay == todayEpochDay) {
            return "Payment Reminder: " + customer + " has " + amount + " pending. Invoice " + invoiceNumber
                    + " is due today.";
        }
        long late = todayEpochDay - dueEpochDay;
        return "Payment Reminder: " + customer + " has " + amount + " pending. Invoice " + invoiceNumber
                + " was due on " + longDate(dueEpochDay) + " (" + late + (late == 1 ? " day overdue)." : " days overdue).");
    }

    /** Polite WhatsApp message for the customer. */
    public static String whatsApp(String customer, String invoiceNumber, long invoiceDay, long totalPaise,
                                  long balancePaise, long dueEpochDay, long todayEpochDay,
                                  String businessName, String paymentDetails) {
        StringBuilder sb = new StringBuilder();
        sb.append("Dear ").append(customer).append(",\n\n");
        sb.append("This is a friendly reminder that ").append(MoneyUtils.format(balancePaise))
                .append(" is pending against invoice ").append(invoiceNumber)
                .append(" dated ").append(longDate(invoiceDay))
                .append(" (invoice total ").append(MoneyUtils.format(totalPaise)).append(").\n");
        if (dueEpochDay < todayEpochDay) {
            sb.append("The payment was due on ").append(longDate(dueEpochDay)).append(".\n");
        } else if (dueEpochDay == todayEpochDay) {
            sb.append("The payment is due today.\n");
        } else {
            sb.append("The due date is ").append(longDate(dueEpochDay)).append(".\n");
        }
        if (paymentDetails != null && !paymentDetails.trim().isEmpty()) {
            sb.append("\nPayment details: ").append(paymentDetails.trim()).append("\n");
        }
        sb.append("\nPlease ignore this message if you have already paid. Thank you!");
        if (businessName != null && !businessName.trim().isEmpty()) {
            sb.append("\n\nRegards,\n").append(businessName.trim());
        }
        return sb.toString();
    }

    /** Weekly summary notification text. */
    public static String weeklySummary(int overdueCount, long overduePaise, int pendingCount, long pendingPaise) {
        return overdueCount + (overdueCount == 1 ? " invoice is" : " invoices are") + " overdue ("
                + MoneyUtils.format(overduePaise) + "). Total pending from " + pendingCount
                + (pendingCount == 1 ? " invoice: " : " invoices: ") + MoneyUtils.format(pendingPaise) + ".";
    }
}
