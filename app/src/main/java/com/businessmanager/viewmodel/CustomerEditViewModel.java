package com.businessmanager.viewmodel;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.businessmanager.data.entity.Customer;
import com.businessmanager.data.repository.CustomerRepository;
import com.businessmanager.data.repository.RepoResult;
import com.businessmanager.ui.common.SingleEvent;
import com.businessmanager.utils.AppExecutors;

/** Loads a customer for editing (once) and saves the form. */
public class CustomerEditViewModel extends AndroidViewModel {

    private final CustomerRepository repository;
    private final MutableLiveData<Customer> loaded = new MutableLiveData<>();
    private final MutableLiveData<Boolean> saving = new MutableLiveData<>(false);
    private final MutableLiveData<SingleEvent<RepoResult<Long>>> saveResult = new MutableLiveData<>();

    private long customerId = -1;
    /** True once the form has been filled from the database — never overwrite the user's typing after that. */
    private boolean formFilled = false;

    public CustomerEditViewModel(@NonNull Application application) {
        super(application);
        repository = new CustomerRepository(application);
    }

    public void start(long id) {
        if (customerId == id) return; // already started (e.g. after rotation)
        customerId = id;
        if (id > 0) {
            AppExecutors.run(() -> repository.getSync(id), loaded::setValue);
        } else {
            loaded.setValue(new Customer());
        }
    }

    public boolean isNew() {
        return customerId <= 0;
    }

    /** Emits the customer to edit (a blank one for "Add"); null if it was deleted. */
    public LiveData<Customer> getLoaded() {
        return loaded;
    }

    public boolean isFormFilled() {
        return formFilled;
    }

    public void markFormFilled() {
        formFilled = true;
    }

    public LiveData<Boolean> isSaving() {
        return saving;
    }

    public LiveData<SingleEvent<RepoResult<Long>>> getSaveResult() {
        return saveResult;
    }

    public void save(Customer customer) {
        if (Boolean.TRUE.equals(saving.getValue())) return; // ignore double taps
        saving.setValue(true);
        AppExecutors.run(() -> repository.saveSync(customer), result -> {
            saving.setValue(false);
            saveResult.setValue(new SingleEvent<>(result));
        });
    }
}
