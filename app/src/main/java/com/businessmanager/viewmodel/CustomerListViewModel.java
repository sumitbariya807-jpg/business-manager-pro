package com.businessmanager.viewmodel;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;

import com.businessmanager.data.model.CustomerSummary;
import com.businessmanager.data.repository.CustomerRepository;

import java.util.List;

/** Customer list with live search and the "show archived" switch. */
public class CustomerListViewModel extends AndroidViewModel {

    private final CustomerRepository repository;
    private final MediatorLiveData<List<CustomerSummary>> customers = new MediatorLiveData<>();
    private LiveData<List<CustomerSummary>> source;

    private String query = "";
    private boolean includeArchived = false;

    public CustomerListViewModel(@NonNull Application application) {
        super(application);
        repository = new CustomerRepository(application);
        reload();
    }

    /** Updates automatically whenever customers, invoices or payments change. */
    public LiveData<List<CustomerSummary>> getCustomers() {
        return customers;
    }

    public String getQuery() {
        return query;
    }

    public boolean isIncludeArchived() {
        return includeArchived;
    }

    public void setQuery(String q) {
        String clean = q == null ? "" : q.trim();
        if (!clean.equals(query)) {
            query = clean;
            reload();
        }
    }

    public void setIncludeArchived(boolean include) {
        if (include != includeArchived) {
            includeArchived = include;
            reload();
        }
    }

    private void reload() {
        if (source != null) {
            customers.removeSource(source);
        }
        source = repository.observeSummaries(query, includeArchived);
        customers.addSource(source, customers::setValue);
    }
}
