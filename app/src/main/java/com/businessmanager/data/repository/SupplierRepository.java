package com.businessmanager.data.repository;

import android.app.Application;

import androidx.annotation.WorkerThread;
import androidx.lifecycle.LiveData;

import com.businessmanager.data.database.AppDatabase;
import com.businessmanager.data.entity.AuditAction;
import com.businessmanager.data.entity.Supplier;

import java.util.List;

public class SupplierRepository extends BaseRepository {

    public SupplierRepository(Application app) {
        this(AppDatabase.getInstance(app));
    }

    public SupplierRepository(AppDatabase db) {
        super(db);
    }

    public LiveData<List<Supplier>> observeAll(String query) {
        return db.supplierDao().observeAll(query == null ? "" : query.trim());
    }

    @WorkerThread
    public RepoResult<Long> saveSync(Supplier s) {
        return tx(() -> {
            s.name = trimToEmpty(s.name);
            s.phone = trimToNull(s.phone);
            s.email = trimToNull(s.email);
            s.address = trimToNull(s.address);
            s.gstin = trimToNull(s.gstin);
            s.notes = trimToNull(s.notes);
            require(!s.name.isEmpty(), "Supplier name is required");
            long now = now();
            s.updatedAt = now;
            if (s.id == 0) {
                s.createdAt = now;
                s.id = db.supplierDao().insert(s);
                audit("supplier", s.id, AuditAction.CREATE, "Supplier " + s.name + " added");
            } else {
                Supplier existing = db.supplierDao().getById(s.id);
                if (existing == null) throw BusinessException.notFound("Supplier no longer exists");
                s.createdAt = existing.createdAt;
                db.supplierDao().update(s);
                audit("supplier", s.id, AuditAction.UPDATE, "Supplier " + s.name + " edited");
            }
            return s.id;
        }, null);
    }

    /** Linked purchases and expenses are kept; they simply lose the supplier link. */
    @WorkerThread
    public RepoResult<Boolean> deleteSync(long id) {
        return tx(() -> {
            Supplier s = db.supplierDao().getById(id);
            if (s == null) throw BusinessException.notFound("Supplier no longer exists");
            db.supplierDao().delete(s);
            audit("supplier", id, AuditAction.DELETE, "Supplier " + s.name + " deleted");
            return true;
        }, null);
    }
}
