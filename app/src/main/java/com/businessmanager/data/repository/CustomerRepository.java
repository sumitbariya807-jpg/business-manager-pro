package com.businessmanager.data.repository;

import android.app.Application;

import androidx.annotation.WorkerThread;
import androidx.lifecycle.LiveData;

import com.businessmanager.data.database.AppDatabase;
import com.businessmanager.data.entity.AuditAction;
import com.businessmanager.data.entity.Customer;
import com.businessmanager.data.model.CustomerSummary;
import com.businessmanager.utils.CustomerValidator;

import java.util.List;

public class CustomerRepository extends BaseRepository {

    public CustomerRepository(Application app) {
        this(AppDatabase.getInstance(app));
    }

    public CustomerRepository(AppDatabase db) {
        super(db);
    }

    public LiveData<List<CustomerSummary>> observeSummaries(String query, boolean includeArchived) {
        return db.customerDao().observeSummaries(query == null ? "" : query.trim(), includeArchived);
    }

    @WorkerThread
    public List<CustomerSummary> searchSync(String query, boolean includeArchived) {
        return db.customerDao().searchSummaries(query == null ? "" : query.trim(), includeArchived);
    }

    public LiveData<CustomerSummary> observeSummary(long id) {
        return db.customerDao().observeSummary(id);
    }

    public LiveData<List<Customer>> observeActive() {
        return db.customerDao().observeActive();
    }

    public LiveData<Customer> observe(long id) {
        return db.customerDao().observeById(id);
    }

    @WorkerThread
    public Customer getSync(long id) {
        return db.customerDao().getById(id);
    }

    @WorkerThread
    public CustomerSummary getSummarySync(long id) {
        return db.customerDao().getSummary(id);
    }

    /** Insert (id == 0) or update. Returns the customer id. */
    @WorkerThread
    public RepoResult<Long> saveSync(Customer input) {
        return tx(() -> {
            String error = firstNonNull(CustomerValidator.validateName(input.name),
                    CustomerValidator.validatePhone(input.phone), CustomerValidator.validateEmail(input.email));
            if (error != null) throw BusinessException.validation(error);
            input.name = trimToEmpty(input.name);
            input.phone = CustomerValidator.normalisePhone(input.phone);
            input.email = trimToNull(input.email);
            input.address = trimToNull(input.address);
            input.companyName = trimToNull(input.companyName);
            input.notes = trimToNull(input.notes);
            Customer samePhone = db.customerDao().findByPhone(input.phone, input.id);
            if (samePhone != null) {
                throw BusinessException.conflict("Phone number already belongs to " + samePhone.name);
            }
            long now = now();
            input.updatedAt = now;
            if (input.id == 0) {
                input.createdAt = now;
                input.id = db.customerDao().insert(input);
                audit("customer", input.id, AuditAction.CREATE, "Customer " + input.name + " added");
            } else {
                Customer existing = db.customerDao().getById(input.id);
                if (existing == null) throw BusinessException.notFound("Customer no longer exists");
                input.createdAt = existing.createdAt;
                db.customerDao().update(input);
                audit("customer", input.id, AuditAction.UPDATE, "Customer " + input.name + " edited");
            }
            return input.id;
        }, null);
    }

    /**
     * Deletes a customer who has no quotations, invoices or payments.
     * Customers with records cannot be deleted (their history would be lost) — archive them instead.
     */
    @WorkerThread
    public RepoResult<Boolean> deleteSync(long id) {
        return tx(() -> {
            Customer c = db.customerDao().getById(id);
            if (c == null) throw BusinessException.notFound("Customer no longer exists");
            db.customerDao().delete(c);
            audit("customer", id, AuditAction.DELETE, "Customer " + c.name + " deleted");
            return true;
        }, "This customer has quotations, invoices or payments, so it cannot be deleted. Archive it instead.");
    }

    @WorkerThread
    public RepoResult<Boolean> setArchivedSync(long id, boolean archived) {
        return tx(() -> {
            Customer c = db.customerDao().getById(id);
            if (c == null) throw BusinessException.notFound("Customer no longer exists");
            c.isArchived = archived;
            c.updatedAt = now();
            db.customerDao().update(c);
            audit("customer", id, AuditAction.UPDATE, (archived ? "Archived " : "Restored ") + c.name);
            return true;
        }, null);
    }

    private static String firstNonNull(String... values) {
        for (String v : values) if (v != null) return v;
        return null;
    }
}
