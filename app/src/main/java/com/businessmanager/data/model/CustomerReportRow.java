package com.businessmanager.data.model;

/** One customer line of the Reports screen. Money in paise. */
public class CustomerReportRow {
    public long customerId;
    public String name;
    public long invoicedPaise;
    public long receivedPaise;
    public long outstandingPaise;
}
