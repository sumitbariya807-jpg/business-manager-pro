package com.businessmanager.data.model;

/** One row in a customer's transaction history (quotation, invoice or payment). */
public final class HistoryItem {

    public enum Type { QUOTATION, INVOICE, PAYMENT }

    /** Colour of the status pill. */
    public enum Tone { POSITIVE, WARNING, NEGATIVE, INFO, NEUTRAL }

    public final Type type;
    public final long id;
    /** QT-2026-001, INV-2026-001, RCPT-2026-001 */
    public final String number;
    public final long epochDay;
    public final String subtitle;
    public final long amountPaise;
    public final String status;
    public final Tone tone;

    public HistoryItem(Type type, long id, String number, long epochDay, String subtitle,
                       long amountPaise, String status, Tone tone) {
        this.type = type;
        this.id = id;
        this.number = number;
        this.epochDay = epochDay;
        this.subtitle = subtitle;
        this.amountPaise = amountPaise;
        this.status = status;
        this.tone = tone;
    }

    /** Stable key for list diffing. */
    public String key() {
        return type.name() + ":" + id;
    }

    public boolean sameContent(HistoryItem o) {
        return number.equals(o.number) && epochDay == o.epochDay && subtitle.equals(o.subtitle)
                && amountPaise == o.amountPaise && status.equals(o.status) && tone == o.tone;
    }
}
