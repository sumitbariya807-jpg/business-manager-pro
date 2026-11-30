package com.businessmanager.reports;

import com.businessmanager.data.model.CategoryTotal;
import com.businessmanager.data.model.CustomerReportRow;

import java.util.ArrayList;
import java.util.List;

/**
 * All numbers of one report period. Money in paise. Plain data, filled by ReportsRepository
 * and turned into screens, PDF and CSV by ReportsFragment / ReportExport.
 */
public final class ReportData {

    public static final class Month {
        public final String label;
        public final long revenuePaise, receivedPaise, costsPaise, cashOutPaise;

        public Month(String label, long revenue, long received, long costs, long cashOut) {
            this.label = label;
            this.revenuePaise = revenue;
            this.receivedPaise = received;
            this.costsPaise = costs;
            this.cashOutPaise = cashOut;
        }

        public long profitPaise() {
            return revenuePaise - costsPaise;
        }
    }

    public String periodLabel = "";
    public long fromDay, toDay;

    // Profit & Loss (accrual: invoices when issued, costs when incurred)
    public long revenuePaise;
    /** GST included in revenue (collected for the government). */
    public long taxPaise;
    public long expensesPaise;
    public long purchaseExpensePaise;
    public long purchaseJobPaise;
    /** Equipment bought — money spent but not deducted from profit. */
    public long purchaseAssetPaise;

    // Cash flow (money actually in and out)
    public long receivedPaise;
    public long purchasesPaidPaise;

    // Position today
    public long receivableNowPaise;
    public long payableNowPaise;

    // Transport & labour
    public long transportChargedPaise, transportCostPaise;
    public long labourChargedPaise, labourCostPaise;

    public final List<Month> months = new ArrayList<>();
    public final List<CategoryTotal> expenseCategories = new ArrayList<>();
    public final List<CategoryTotal> paymentModes = new ArrayList<>();
    public final List<CategoryTotal> itemPurchases = new ArrayList<>();
    public final List<CustomerReportRow> customers = new ArrayList<>();

    /** Revenue minus expenses minus purchases that are expenses or job materials. */
    public long netProfitPaise() {
        return revenuePaise - totalCostsPaise();
    }

    /** Costs deducted from profit (assets excluded). */
    public long totalCostsPaise() {
        return expensesPaise + purchaseExpensePaise + purchaseJobPaise;
    }

    public long totalPurchasesPaise() {
        return purchaseAssetPaise + purchaseExpensePaise + purchaseJobPaise;
    }

    /** Cash out = expenses (paid when recorded) + money paid for purchases. */
    public long cashOutPaise() {
        return expensesPaise + purchasesPaidPaise;
    }

    public long netCashPaise() {
        return receivedPaise - cashOutPaise();
    }

    /** Profit as a share of revenue in basis points (0 when there is no revenue). */
    public int marginBp() {
        if (revenuePaise <= 0) return 0;
        return (int) Math.round(netProfitPaise() * 10000.0 / revenuePaise);
    }

    public boolean isEmpty() {
        return revenuePaise == 0 && receivedPaise == 0 && expensesPaise == 0 && totalPurchasesPaise() == 0
                && receivableNowPaise == 0 && payableNowPaise == 0;
    }
}
