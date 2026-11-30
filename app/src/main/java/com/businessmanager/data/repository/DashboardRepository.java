package com.businessmanager.data.repository;

import android.app.Application;

import androidx.annotation.WorkerThread;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.businessmanager.data.dao.DashboardDao;
import com.businessmanager.data.database.AppDatabase;
import com.businessmanager.data.entity.Expense;
import com.businessmanager.data.entity.Purchase;
import com.businessmanager.data.model.CustomerAmount;
import com.businessmanager.data.model.DashboardSummary;
import com.businessmanager.data.model.MonthlyPoint;
import com.businessmanager.data.model.PaymentListItem;
import com.businessmanager.data.model.RecentItem;
import com.businessmanager.utils.AppExecutors;
import com.businessmanager.utils.DateRange;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Single place where dashboard numbers are calculated — every value comes from a database query.
 *
 * Accounting rules used (also shown in the Reports screen later):
 *  - Revenue      = invoices (not draft, not cancelled) dated in the period. Quotations are never revenue.
 *  - Received     = payments dated in the period (cash).
 *  - Pending      = unpaid balance of all open invoices today (not limited to the period).
 *  - Purchases    = everything bought in the period.
 *  - Net profit   = Revenue - Expenses - purchases marked EXPENSE or JOB_MATERIAL.
 *                   ASSET purchases (equipment you keep) are not deducted as an expense.
 */
public class DashboardRepository {

    private static final int RECENT_LIMIT = 5;
    private static final int CHART_MONTHS = 6;
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd MMM", Locale.ENGLISH);
    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("MMM", Locale.ENGLISH);

    private final AppDatabase db;

    public DashboardRepository(Application application) {
        this(AppDatabase.getInstance(application));
    }

    public DashboardRepository(AppDatabase db) {
        this.db = db;
    }

    /** Calculates the summary on a background thread and delivers it through LiveData. */
    public LiveData<DashboardSummary> loadSummary(DateRange range) {
        MutableLiveData<DashboardSummary> result = new MutableLiveData<>();
        AppExecutors.diskIO().execute(() -> result.postValue(calculateSync(range, LocalDate.now())));
        return result;
    }

    @WorkerThread
    public DashboardSummary calculateSync(DateRange range, LocalDate today) {
        DashboardDao d = db.dashboardDao();
        long from = range.startEpochDay();
        long to = range.endEpochDay();

        long revenue = d.revenue(from, to);
        long received = d.received(from, to);
        long pending = d.pendingNow();
        long expenses = db.expenseDao().total(from, to);
        long purchases = db.purchaseDao().total(from, to);
        long chargedPurchases = db.purchaseDao().totalCharged(from, to);
        long net = revenue - expenses - chargedPurchases;

        YearMonth thisMonth = YearMonth.from(today);
        long monthStart = thisMonth.atDay(1).toEpochDay();
        long monthEnd = thisMonth.atEndOfMonth().toEpochDay();
        int quotationsThisMonth = db.quotationDao().countBetween(monthStart, monthEnd);
        int invoicesThisMonth = d.invoiceCount(monthStart, monthEnd);
        int pendingInvoices = d.openInvoiceCount();
        int overdue = d.overdueCount(today.toEpochDay());

        List<RecentItem> recentPayments = new ArrayList<>();
        for (PaymentListItem p : db.paymentDao().getRecent(from, to, RECENT_LIMIT)) {
            String sub = day(p.paymentDate) + " · " + modeLabel(p.mode.name())
                    + (p.invoiceNumber != null ? " · " + p.invoiceNumber : "");
            recentPayments.add(new RecentItem(p.customerName, sub, p.amountPaise));
        }
        List<RecentItem> recentExpenses = new ArrayList<>();
        for (Expense e : db.expenseDao().getRecent(from, to, RECENT_LIMIT)) {
            recentExpenses.add(new RecentItem(e.title,
                    day(e.expenseDate) + " · " + modeLabel(e.category.name()), e.amountPaise));
        }
        List<RecentItem> recentPurchases = new ArrayList<>();
        for (Purchase p : db.purchaseDao().getRecent(from, to, RECENT_LIMIT)) {
            String sub = day(p.purchaseDate) + " · " + modeLabel(p.accountingType.name())
                    + (p.payablePaise() > 0 ? " · payable" : "");
            recentPurchases.add(new RecentItem(p.itemName, sub, p.totalPaise));
        }
        List<RecentItem> top = new ArrayList<>();
        for (CustomerAmount c : d.topCustomers(from, to, RECENT_LIMIT)) {
            top.add(new RecentItem(c.name, "Invoiced in period", c.amountPaise));
        }

        List<MonthlyPoint> monthly = new ArrayList<>();
        boolean anyMonthlyData = false;
        YearMonth last = YearMonth.from(range.getEnd());
        for (int i = CHART_MONTHS - 1; i >= 0; i--) {
            YearMonth ym = last.minusMonths(i);
            long s = ym.atDay(1).toEpochDay();
            long e = ym.atEndOfMonth().toEpochDay();
            long income = d.revenue(s, e);
            long cost = db.expenseDao().total(s, e) + db.purchaseDao().totalCharged(s, e);
            anyMonthlyData |= income != 0 || cost != 0;
            monthly.add(new MonthlyPoint(ym.format(MONTH), income, cost));
        }
        if (!anyMonthlyData) {
            monthly.clear(); // shows the empty-state text instead of an empty chart
        }

        return new DashboardSummary(range, revenue, received, pending, expenses, purchases, net,
                quotationsThisMonth, invoicesThisMonth, pendingInvoices, overdue,
                recentPayments, recentExpenses, recentPurchases, top, monthly);
    }

    private static String day(long epochDay) {
        return LocalDate.ofEpochDay(epochDay).format(DAY);
    }

    /** BANK_TRANSFER -> "Bank transfer" */
    static String modeLabel(String enumName) {
        String s = enumName.replace('_', ' ').toLowerCase(Locale.ENGLISH);
        if (s.equals("upi")) return "UPI";
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
}
