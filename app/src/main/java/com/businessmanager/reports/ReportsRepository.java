package com.businessmanager.reports;

import android.app.Application;

import androidx.annotation.WorkerThread;

import com.businessmanager.data.dao.DashboardDao;
import com.businessmanager.data.database.AppDatabase;
import com.businessmanager.data.entity.AccountingType;
import com.businessmanager.data.entity.ExpenseCategory;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Reads every report figure from the database for one period. */
public class ReportsRepository {

    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("MMM yy", Locale.ENGLISH);

    private final AppDatabase db;

    public ReportsRepository(Application app) {
        this(AppDatabase.getInstance(app));
    }

    public ReportsRepository(AppDatabase db) {
        this.db = db;
    }

    @WorkerThread
    public ReportData loadSync(int periodOption, LocalDate today) {
        LocalDate[] r = ReportPeriods.range(periodOption, today);
        long from = r[0].toEpochDay(), to = r[1].toEpochDay();
        DashboardDao d = db.dashboardDao();
        ReportData data = new ReportData();
        data.periodLabel = ReportPeriods.label(periodOption, today);
        data.fromDay = from;
        data.toDay = to;

        data.revenuePaise = d.revenue(from, to);
        data.taxPaise = d.taxInvoiced(from, to);
        data.expensesPaise = db.expenseDao().total(from, to);
        data.purchaseAssetPaise = db.purchaseDao().totalByType(from, to, AccountingType.ASSET.name());
        data.purchaseExpensePaise = db.purchaseDao().totalByType(from, to, AccountingType.EXPENSE.name());
        data.purchaseJobPaise = db.purchaseDao().totalByType(from, to, AccountingType.JOB_MATERIAL.name());

        data.receivedPaise = d.received(from, to);
        data.purchasesPaidPaise = db.purchaseDao().paidBetween(from, to);
        data.receivableNowPaise = d.pendingNow();
        data.payableNowPaise = db.purchaseDao().totalPayable();

        data.transportChargedPaise = d.transportInvoiced(from, to);
        data.transportCostPaise = db.expenseDao().totalForCategory(from, to, ExpenseCategory.TRANSPORTATION.name())
                + db.expenseDao().totalForCategory(from, to, ExpenseCategory.FUEL.name());
        data.labourChargedPaise = d.labourInvoiced(from, to);
        data.labourCostPaise = db.expenseDao().totalForCategory(from, to, ExpenseCategory.LABOUR.name());

        data.expenseCategories.addAll(db.expenseDao().totalsByCategory(from, to));
        data.paymentModes.addAll(db.paymentDao().totalsByMode(from, to));
        data.itemPurchases.addAll(db.purchaseDao().totalsByItem(from, to));
        data.customers.addAll(d.customerReport(from, to));

        for (YearMonth ym : ReportPeriods.chartMonths(r[0], r[1], today)) {
            long s = Math.max(from, ym.atDay(1).toEpochDay());
            long e = Math.min(to, ym.atEndOfMonth().toEpochDay());
            long expenses = db.expenseDao().total(s, e);
            long costs = expenses + db.purchaseDao().totalCharged(s, e);
            data.months.add(new ReportData.Month(ym.format(MONTH), d.revenue(s, e), d.received(s, e), costs,
                    expenses + db.purchaseDao().paidBetween(s, e)));
        }
        return data;
    }
}
