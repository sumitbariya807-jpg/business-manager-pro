package com.businessmanager.data.model;

import com.businessmanager.utils.DateRange;

import java.util.Collections;
import java.util.List;

/**
 * Everything the dashboard shows for one date range. All amounts are in paise (long).
 * Built by DashboardRepository from database queries — never from hardcoded numbers.
 */
public final class DashboardSummary {

    public final DateRange range;

    public final long totalRevenuePaise;
    public final long paymentsReceivedPaise;
    public final long pendingPaymentsPaise;
    public final long totalExpensesPaise;
    public final long totalPurchasesPaise;
    /** Revenue minus costs. Negative value = net loss. */
    public final long netPaise;

    public final int quotationsThisMonth;
    public final int invoicesThisMonth;
    public final int pendingInvoices;
    public final int overduePayments;

    public final List<RecentItem> recentPayments;
    public final List<RecentItem> recentExpenses;
    public final List<RecentItem> recentPurchases;
    public final List<RecentItem> topCustomers;
    public final List<MonthlyPoint> monthly;

    public DashboardSummary(DateRange range,
                            long totalRevenuePaise,
                            long paymentsReceivedPaise,
                            long pendingPaymentsPaise,
                            long totalExpensesPaise,
                            long totalPurchasesPaise,
                            long netPaise,
                            int quotationsThisMonth,
                            int invoicesThisMonth,
                            int pendingInvoices,
                            int overduePayments,
                            List<RecentItem> recentPayments,
                            List<RecentItem> recentExpenses,
                            List<RecentItem> recentPurchases,
                            List<RecentItem> topCustomers,
                            List<MonthlyPoint> monthly) {
        this.range = range;
        this.totalRevenuePaise = totalRevenuePaise;
        this.paymentsReceivedPaise = paymentsReceivedPaise;
        this.pendingPaymentsPaise = pendingPaymentsPaise;
        this.totalExpensesPaise = totalExpensesPaise;
        this.totalPurchasesPaise = totalPurchasesPaise;
        this.netPaise = netPaise;
        this.quotationsThisMonth = quotationsThisMonth;
        this.invoicesThisMonth = invoicesThisMonth;
        this.pendingInvoices = pendingInvoices;
        this.overduePayments = overduePayments;
        this.recentPayments = Collections.unmodifiableList(recentPayments);
        this.recentExpenses = Collections.unmodifiableList(recentExpenses);
        this.recentPurchases = Collections.unmodifiableList(recentPurchases);
        this.topCustomers = Collections.unmodifiableList(topCustomers);
        this.monthly = Collections.unmodifiableList(monthly);
    }

    public boolean isLoss() {
        return netPaise < 0;
    }
}
