package com.businessmanager.viewmodel;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;

import com.businessmanager.data.entity.Customer;
import com.businessmanager.data.entity.InvoiceStatus;
import com.businessmanager.data.entity.QuotationStatus;
import com.businessmanager.data.model.CustomerSummary;
import com.businessmanager.data.model.HistoryItem;
import com.businessmanager.data.model.InvoiceListItem;
import com.businessmanager.data.model.PaymentListItem;
import com.businessmanager.data.model.QuotationListItem;
import com.businessmanager.data.repository.CustomerRepository;
import com.businessmanager.data.repository.InvoiceRepository;
import com.businessmanager.data.repository.PaymentRepository;
import com.businessmanager.data.repository.QuotationRepository;
import com.businessmanager.data.repository.RepoResult;
import com.businessmanager.ui.common.SingleEvent;
import com.businessmanager.utils.AppExecutors;
import com.businessmanager.utils.Formatters;
import com.businessmanager.utils.InvoiceStatusCalculator;
import com.businessmanager.utils.MoneyUtils;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** Customer profile: details, live totals, and quotation / invoice / payment history. */
public class CustomerDetailViewModel extends AndroidViewModel {

    public enum Tab { HISTORY, QUOTATIONS, INVOICES, PAYMENTS }

    public enum Action { ARCHIVE, RESTORE, DELETE }

    public static final class ActionResult {
        public final Action action;
        public final RepoResult<Boolean> result;

        ActionResult(Action action, RepoResult<Boolean> result) {
            this.action = action;
            this.result = result;
        }
    }

    private final CustomerRepository customers;
    private final QuotationRepository quotations;
    private final InvoiceRepository invoices;
    private final PaymentRepository payments;

    private LiveData<Customer> customer;
    private LiveData<CustomerSummary> summary;

    private final MediatorLiveData<List<HistoryItem>> quotationItems = new MediatorLiveData<>();
    private final MediatorLiveData<List<HistoryItem>> invoiceItems = new MediatorLiveData<>();
    private final MediatorLiveData<List<HistoryItem>> paymentItems = new MediatorLiveData<>();
    private final MutableLiveData<Tab> tab = new MutableLiveData<>(Tab.HISTORY);
    private final MediatorLiveData<List<HistoryItem>> visibleItems = new MediatorLiveData<>();
    private final MutableLiveData<SingleEvent<ActionResult>> actionResult = new MutableLiveData<>();

    private long customerId = -1;

    public CustomerDetailViewModel(@NonNull Application application) {
        super(application);
        customers = new CustomerRepository(application);
        quotations = new QuotationRepository(application);
        invoices = new InvoiceRepository(application);
        payments = new PaymentRepository(application);
    }

    public void start(long id) {
        if (customerId == id) return;
        customerId = id;
        customer = customers.observe(id);
        summary = customers.observeSummary(id);

        quotationItems.addSource(quotations.observeForCustomer(id), list -> quotationItems.setValue(mapQuotations(list)));
        invoiceItems.addSource(invoices.observeForCustomer(id), list -> invoiceItems.setValue(mapInvoices(list)));
        paymentItems.addSource(payments.observeForCustomer(id), list -> paymentItems.setValue(mapPayments(list)));

        visibleItems.addSource(tab, t -> rebuildVisible());
        visibleItems.addSource(quotationItems, l -> rebuildVisible());
        visibleItems.addSource(invoiceItems, l -> rebuildVisible());
        visibleItems.addSource(paymentItems, l -> rebuildVisible());
    }

    public long getCustomerId() {
        return customerId;
    }

    public LiveData<Customer> getCustomer() {
        return customer;
    }

    public LiveData<CustomerSummary> getSummary() {
        return summary;
    }

    public LiveData<List<HistoryItem>> getVisibleItems() {
        return visibleItems;
    }

    public LiveData<Tab> getTab() {
        return tab;
    }

    public void setTab(Tab t) {
        if (t != tab.getValue()) tab.setValue(t);
    }

    public LiveData<SingleEvent<ActionResult>> getActionResult() {
        return actionResult;
    }

    public void setArchived(boolean archived) {
        Action a = archived ? Action.ARCHIVE : Action.RESTORE;
        AppExecutors.run(() -> customers.setArchivedSync(customerId, archived),
                r -> actionResult.setValue(new SingleEvent<>(new ActionResult(a, r))));
    }

    public void delete() {
        AppExecutors.run(() -> customers.deleteSync(customerId),
                r -> actionResult.setValue(new SingleEvent<>(new ActionResult(Action.DELETE, r))));
    }

    // ------------------------------------------------------------------ list building

    private void rebuildVisible() {
        Tab t = tab.getValue();
        List<HistoryItem> out = new ArrayList<>();
        if (t == Tab.QUOTATIONS) {
            addAll(out, quotationItems.getValue());
        } else if (t == Tab.INVOICES) {
            addAll(out, invoiceItems.getValue());
        } else if (t == Tab.PAYMENTS) {
            addAll(out, paymentItems.getValue());
        } else {
            addAll(out, quotationItems.getValue());
            addAll(out, invoiceItems.getValue());
            addAll(out, paymentItems.getValue());
            // Newest first; on the same day: payment, then invoice, then quotation.
            Collections.sort(out, Comparator
                    .comparingLong((HistoryItem h) -> h.epochDay).reversed()
                    .thenComparing((HistoryItem h) -> h.type.ordinal(), Comparator.reverseOrder())
                    .thenComparing((HistoryItem h) -> h.id, Comparator.reverseOrder()));
        }
        visibleItems.setValue(out);
    }

    private static void addAll(List<HistoryItem> out, List<HistoryItem> in) {
        if (in != null) out.addAll(in);
    }

    public static List<HistoryItem> mapQuotations(List<QuotationListItem> list) {
        List<HistoryItem> out = new ArrayList<>();
        if (list == null) return out;
        for (QuotationListItem q : list) {
            String status;
            HistoryItem.Tone tone;
            if (q.invoiceNumber != null) {
                status = "Invoiced";
                tone = HistoryItem.Tone.INFO;
            } else if (q.status == QuotationStatus.ACCEPTED) {
                status = "Accepted";
                tone = HistoryItem.Tone.POSITIVE;
            } else if (q.status == QuotationStatus.REJECTED) {
                status = "Rejected";
                tone = HistoryItem.Tone.NEGATIVE;
            } else {
                status = "Pending";
                tone = HistoryItem.Tone.WARNING;
            }
            String sub = "Quotation · " + Formatters.date(q.quotationDate)
                    + (q.projectName != null ? " · " + q.projectName : "")
                    + (q.invoiceNumber != null ? " · " + q.invoiceNumber : "");
            out.add(new HistoryItem(HistoryItem.Type.QUOTATION, q.id, q.quotationNumber, q.quotationDate,
                    sub, q.grandTotalPaise, status, tone));
        }
        return out;
    }

    public static List<HistoryItem> mapInvoices(List<InvoiceListItem> list) {
        List<HistoryItem> out = new ArrayList<>();
        if (list == null) return out;
        long today = LocalDate.now().toEpochDay();
        for (InvoiceListItem i : list) {
            InvoiceStatus s = InvoiceStatusCalculator.effectiveStatus(i.status, i.totalPaise, i.amountPaidPaise,
                    i.dueDate, today);
            HistoryItem.Tone tone;
            switch (s) {
                case PAID: tone = HistoryItem.Tone.POSITIVE; break;
                case PARTIALLY_PAID: tone = HistoryItem.Tone.WARNING; break;
                case OVERDUE: tone = HistoryItem.Tone.NEGATIVE; break;
                case UNPAID: tone = HistoryItem.Tone.INFO; break;
                default: tone = HistoryItem.Tone.NEUTRAL; break;
            }
            String status = s == InvoiceStatus.OVERDUE
                    ? "Overdue " + InvoiceStatusCalculator.overdueDays(i.dueDate, today) + "d"
                    : Formatters.enumLabel(s.name());
            String sub = "Invoice · " + Formatters.date(i.invoiceDate);
            if (s == InvoiceStatus.UNPAID || s == InvoiceStatus.PARTIALLY_PAID || s == InvoiceStatus.OVERDUE) {
                sub += " · Due " + Formatters.date(i.dueDate) + " · Balance " + MoneyUtils.format(i.balancePaise());
            }
            out.add(new HistoryItem(HistoryItem.Type.INVOICE, i.id, i.invoiceNumber, i.invoiceDate,
                    sub, i.totalPaise, status, tone));
        }
        return out;
    }

    public static List<HistoryItem> mapPayments(List<PaymentListItem> list) {
        List<HistoryItem> out = new ArrayList<>();
        if (list == null) return out;
        for (PaymentListItem p : list) {
            String sub = "Payment · " + Formatters.date(p.paymentDate)
                    + (p.invoiceNumber != null ? " · for " + p.invoiceNumber : " · not allocated");
            out.add(new HistoryItem(HistoryItem.Type.PAYMENT, p.id, p.receiptNumber, p.paymentDate,
                    sub, p.amountPaise, Formatters.enumLabel(p.mode.name()), HistoryItem.Tone.POSITIVE));
        }
        return out;
    }
}
