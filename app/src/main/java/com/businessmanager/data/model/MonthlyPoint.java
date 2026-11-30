package com.businessmanager.data.model;

/** One bar pair in the "Monthly income vs expenses" chart. */
public final class MonthlyPoint {

    /** Short month label, e.g. "Nov". */
    public final String label;
    public final long incomePaise;
    public final long expensePaise;

    public MonthlyPoint(String label, long incomePaise, long expensePaise) {
        this.label = label;
        this.incomePaise = incomePaise;
        this.expensePaise = expensePaise;
    }
}
