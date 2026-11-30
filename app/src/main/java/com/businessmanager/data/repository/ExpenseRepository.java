package com.businessmanager.data.repository;

import android.app.Application;

import androidx.annotation.WorkerThread;
import androidx.lifecycle.LiveData;

import com.businessmanager.data.database.AppDatabase;
import com.businessmanager.data.entity.AuditAction;
import com.businessmanager.data.entity.Expense;
import com.businessmanager.data.model.CategoryTotal;
import com.businessmanager.utils.MoneyUtils;

import java.util.List;

public class ExpenseRepository extends BaseRepository {

    public ExpenseRepository(Application app) {
        this(AppDatabase.getInstance(app));
    }

    public ExpenseRepository(AppDatabase db) {
        super(db);
    }

    /** @param category "" for all, or an ExpenseCategory name */
    public LiveData<List<Expense>> observeList(long fromDay, long toDay, String category, String query) {
        return db.expenseDao().observeList(fromDay, toDay, category == null ? "" : category,
                query == null ? "" : query.trim());
    }

    @WorkerThread
    public long totalSync(long fromDay, long toDay) {
        return db.expenseDao().total(fromDay, toDay);
    }

    @WorkerThread
    public List<CategoryTotal> totalsByCategorySync(long fromDay, long toDay) {
        return db.expenseDao().totalsByCategory(fromDay, toDay);
    }

    @WorkerThread
    public RepoResult<Long> saveSync(Expense e) {
        return tx(() -> {
            e.title = trimToEmpty(e.title);
            e.description = trimToNull(e.description);
            e.vendorName = trimToNull(e.vendorName);
            require(!e.title.isEmpty(), "Expense title is required");
            require(e.amountPaise > 0, "Amount must be more than zero");
            require(e.expenseDate > 0, "Date is required");
            require(e.supplierId == null || db.supplierDao().getById(e.supplierId) != null,
                    "Supplier no longer exists");
            long now = now();
            e.updatedAt = now;
            if (e.id == 0) {
                e.createdAt = now;
                e.id = db.expenseDao().insert(e);
                audit("expense", e.id, AuditAction.CREATE, e.title + " " + MoneyUtils.format(e.amountPaise));
            } else {
                Expense old = db.expenseDao().getById(e.id);
                if (old == null) throw BusinessException.notFound("Expense no longer exists");
                e.createdAt = old.createdAt;
                db.expenseDao().update(e);
                audit("expense", e.id, AuditAction.UPDATE, e.title + " " + MoneyUtils.format(e.amountPaise)
                        + " (was " + MoneyUtils.format(old.amountPaise) + ")");
            }
            return e.id;
        }, null);
    }

    @WorkerThread
    public RepoResult<Boolean> deleteSync(long id) {
        return tx(() -> {
            Expense e = db.expenseDao().getById(id);
            if (e == null) throw BusinessException.notFound("Expense no longer exists");
            db.expenseDao().delete(e);
            audit("expense", id, AuditAction.DELETE, "Deleted " + e.title + " " + MoneyUtils.format(e.amountPaise));
            return true;
        }, null);
    }
}
