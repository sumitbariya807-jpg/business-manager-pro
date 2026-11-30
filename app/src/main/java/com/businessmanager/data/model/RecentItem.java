package com.businessmanager.data.model;

/** One row in a dashboard list (recent payment, expense, purchase or top customer). */
public final class RecentItem {

    public final String title;
    public final String subtitle;
    public final long amountPaise;

    public RecentItem(String title, String subtitle, long amountPaise) {
        this.title = title;
        this.subtitle = subtitle;
        this.amountPaise = amountPaise;
    }
}
