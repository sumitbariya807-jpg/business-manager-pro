package com.businessmanager.viewmodel;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;

import com.businessmanager.data.database.AppDatabase;
import com.businessmanager.data.entity.BusinessProfile;
import com.businessmanager.data.entity.Customer;
import com.businessmanager.data.entity.Quotation;
import com.businessmanager.data.model.InvoiceWithItems;
import com.businessmanager.data.model.PaymentListItem;
import com.businessmanager.data.repository.CustomerRepository;
import com.businessmanager.data.repository.InvoiceRepository;
import com.businessmanager.data.repository.PaymentRepository;
import com.businessmanager.data.repository.ReminderRepository;
import com.businessmanager.data.repository.RepoResult;
import com.businessmanager.data.repository.SettingsRepository;
import com.businessmanager.pdf.PdfService;
import com.businessmanager.ui.common.PdfFlow;
import com.businessmanager.ui.common.SingleEvent;
import com.businessmanager.utils.AppExecutors;

import java.util.List;
import java.util.concurrent.Callable;

/** One invoice: live data, payments, status actions and PDF generation. */
public class InvoiceDetailViewModel extends AndroidViewModel {

    public static final class Event {
        public final String tag;
        public final RepoResult<?> result;
        public final PdfFlow.Purpose purpose;

        Event(String tag, RepoResult<?> result, PdfFlow.Purpose purpose) {
            this.tag = tag;
            this.result = result;
            this.purpose = purpose;
        }
    }

    public static final String ISSUE = "issue", CANCEL = "cancel", DELETE = "delete", RESOLVE = "resolve", PDF = "pdf";

    private final InvoiceRepository invoices;
    private final PaymentRepository payments;
    private final CustomerRepository customers;
    private final ReminderRepository reminders;
    private final LiveData<BusinessProfile> profile;

    private LiveData<InvoiceWithItems> invoice;
    private LiveData<List<PaymentListItem>> paymentList;
    private final MediatorLiveData<Customer> customer = new MediatorLiveData<>();
    private final MutableLiveData<String> quotationNumber = new MutableLiveData<>();
    private final MutableLiveData<Boolean> busy = new MutableLiveData<>(false);
    private final MutableLiveData<SingleEvent<Event>> events = new MutableLiveData<>();
    private LiveData<Customer> customerSource;
    private long customerId = -1, invoiceId = -1;
    private boolean quotationLoaded;

    public InvoiceDetailViewModel(@NonNull Application app) {
        super(app);
        invoices = new InvoiceRepository(app);
        payments = new PaymentRepository(app);
        customers = new CustomerRepository(app);
        reminders = new ReminderRepository(app);
        profile = new SettingsRepository(app).observeProfile();
    }

    public void start(long id) {
        if (invoiceId == id) return;
        invoiceId = id;
        invoice = invoices.observeWithItems(id);
        paymentList = payments.observeForInvoice(id);
        customer.addSource(invoice, w -> {
            if (w == null) return;
            if (w.invoice.customerId != customerId) {
                if (customerSource != null) customer.removeSource(customerSource);
                customerId = w.invoice.customerId;
                customerSource = customers.observe(customerId);
                customer.addSource(customerSource, customer::setValue);
            }
            if (!quotationLoaded && w.invoice.quotationId != null) {
                quotationLoaded = true;
                long qid = w.invoice.quotationId;
                AppExecutors.run(() -> {
                    Quotation q = AppDatabase.getInstance(getApplication()).quotationDao().getById(qid);
                    return q == null ? null : q.quotationNumber;
                }, quotationNumber::setValue);
            }
        });
    }

    public long getInvoiceId() { return invoiceId; }
    public LiveData<InvoiceWithItems> getInvoice() { return invoice; }
    public LiveData<List<PaymentListItem>> getPayments() { return paymentList; }
    public LiveData<Customer> getCustomer() { return customer; }
    public LiveData<String> getQuotationNumber() { return quotationNumber; }
    public LiveData<BusinessProfile> getProfile() { return profile; }
    public LiveData<Boolean> isBusy() { return busy; }
    public LiveData<SingleEvent<Event>> getEvents() { return events; }

    public void issue() { run(ISSUE, () -> invoices.issueDraftSync(invoiceId)); }
    public void cancel(String reason) { run(CANCEL, () -> invoices.cancelSync(invoiceId, reason)); }
    public void delete() { run(DELETE, () -> invoices.deleteSync(invoiceId)); }
    public void resolveReminders() { run(RESOLVE, () -> reminders.resolveSync(invoiceId)); }

    public void pdf(PdfFlow.Purpose purpose) {
        if (Boolean.TRUE.equals(busy.getValue())) return;
        busy.setValue(true);
        AppExecutors.run(() -> PdfService.invoice(getApplication(), invoiceId), r -> {
            busy.setValue(false);
            events.setValue(new SingleEvent<>(new Event(PDF, r, purpose)));
        });
    }

    private void run(String tag, Callable<? extends RepoResult<?>> work) {
        if (Boolean.TRUE.equals(busy.getValue())) return;
        busy.setValue(true);
        AppExecutors.run(work, r -> {
            busy.setValue(false);
            events.setValue(new SingleEvent<>(new Event(tag, r, null)));
        });
    }

}
