package com.businessmanager.viewmodel;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;
import androidx.lifecycle.MutableLiveData;

import com.businessmanager.data.entity.BusinessProfile;
import com.businessmanager.data.entity.Customer;
import com.businessmanager.data.entity.Invoice;
import com.businessmanager.data.entity.QuotationStatus;
import com.businessmanager.data.model.QuotationWithItems;
import com.businessmanager.data.repository.CustomerRepository;
import com.businessmanager.data.repository.QuotationRepository;
import com.businessmanager.data.repository.RepoResult;
import com.businessmanager.data.repository.SettingsRepository;
import com.businessmanager.pdf.PdfService;
import com.businessmanager.ui.common.SingleEvent;
import com.businessmanager.utils.AppExecutors;

import java.io.File;
import java.time.LocalDate;

/** Quotation detail: live data, status changes, conversion, PDF generation. */
public class QuotationDetailViewModel extends AndroidViewModel {

    public enum Action { STATUS, TOGGLE_UPGRADE, DUPLICATE, DELETE, CONVERT }

    public enum PdfPurpose { PREVIEW, WHATSAPP, GMAIL, SHARE, PRINT, SAVE, OPEN }

    public static final class ActionResult {
        public final Action action;
        public final RepoResult<?> result;

        ActionResult(Action action, RepoResult<?> result) {
            this.action = action;
            this.result = result;
        }
    }

    public static final class PdfResult {
        public final PdfPurpose purpose;
        public final RepoResult<File> result;

        PdfResult(PdfPurpose purpose, RepoResult<File> result) {
            this.purpose = purpose;
            this.result = result;
        }
    }

    private final QuotationRepository quotations;
    private final CustomerRepository customers;
    private final LiveData<BusinessProfile> profile;

    private LiveData<QuotationWithItems> quotation;
    private LiveData<Invoice> convertedInvoice;
    private final MediatorLiveData<Customer> customer = new MediatorLiveData<>();
    private LiveData<Customer> customerSource;
    private long customerSourceId = -1;

    private final MutableLiveData<Boolean> busy = new MutableLiveData<>(false);
    private final MutableLiveData<SingleEvent<ActionResult>> actionResult = new MutableLiveData<>();
    private final MutableLiveData<SingleEvent<PdfResult>> pdfResult = new MutableLiveData<>();

    private long quotationId = -1;

    public QuotationDetailViewModel(@NonNull Application app) {
        super(app);
        quotations = new QuotationRepository(app);
        customers = new CustomerRepository(app);
        profile = new SettingsRepository(app).observeProfile();
    }

    public void start(long id) {
        if (quotationId == id) return;
        quotationId = id;
        quotation = quotations.observeWithItems(id);
        convertedInvoice = quotations.observeConvertedInvoice(id);
        customer.addSource(quotation, q -> {
            if (q == null || q.quotation.customerId == customerSourceId) return;
            if (customerSource != null) customer.removeSource(customerSource);
            customerSourceId = q.quotation.customerId;
            customerSource = customers.observe(customerSourceId);
            customer.addSource(customerSource, customer::setValue);
        });
    }

    public long getQuotationId() {
        return quotationId;
    }

    public LiveData<QuotationWithItems> getQuotation() {
        return quotation;
    }

    public LiveData<Customer> getCustomer() {
        return customer;
    }

    public LiveData<Invoice> getConvertedInvoice() {
        return convertedInvoice;
    }

    public LiveData<BusinessProfile> getProfile() {
        return profile;
    }

    public LiveData<Boolean> isBusy() {
        return busy;
    }

    public LiveData<SingleEvent<ActionResult>> getActionResult() {
        return actionResult;
    }

    public LiveData<SingleEvent<PdfResult>> getPdfResult() {
        return pdfResult;
    }

    public void setStatus(QuotationStatus status) {
        run(Action.STATUS, () -> quotations.updateStatusSync(quotationId, status));
    }

    public void setUpgradeSelected(long itemId, boolean selected) {
        run(Action.TOGGLE_UPGRADE, () -> quotations.setOptionalSelectedSync(quotationId, itemId, selected));
    }

    public void duplicate() {
        run(Action.DUPLICATE, () -> quotations.duplicateSync(quotationId));
    }

    public void delete() {
        run(Action.DELETE, () -> quotations.deleteSync(quotationId));
    }

    public void convert(LocalDate invoiceDate, LocalDate dueDate) {
        run(Action.CONVERT, () -> quotations.convertToInvoiceSync(quotationId, invoiceDate, dueDate));
    }

    public void generatePdf(PdfPurpose purpose) {
        if (Boolean.TRUE.equals(busy.getValue())) return;
        busy.setValue(true);
        AppExecutors.run(() -> PdfService.quotation(getApplication(), quotationId), r -> {
            busy.setValue(false);
            pdfResult.setValue(new SingleEvent<>(new PdfResult(purpose, r)));
        });
    }

    private void run(Action action, java.util.concurrent.Callable<RepoResult<?>> work) {
        if (Boolean.TRUE.equals(busy.getValue())) return;
        busy.setValue(true);
        AppExecutors.run(work, r -> {
            busy.setValue(false);
            actionResult.setValue(new SingleEvent<>(new ActionResult(action, r)));
        });
    }
}
