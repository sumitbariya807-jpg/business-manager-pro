package com.businessmanager.data.repository;

import android.database.sqlite.SQLiteConstraintException;
import android.util.Log;

import com.businessmanager.data.database.AppDatabase;
import com.businessmanager.data.entity.AuditAction;
import com.businessmanager.data.entity.AuditLog;

import java.time.LocalDate;
import java.util.concurrent.Callable;

/** Shared transaction, error-handling and audit helpers for all repositories. */
abstract class BaseRepository {

    private static final String TAG = "BusinessManagerRepo";

    protected final AppDatabase db;

    protected BaseRepository(AppDatabase db) {
        this.db = db;
    }

    /**
     * Runs {@code body} in ONE database transaction: either everything is saved or nothing is.
     *
     * @param constraintMessage message shown if SQLite rejects the change (unique number,
     *                          foreign key...); null for a generic message
     */
    protected <T> RepoResult<T> tx(Callable<T> body, String constraintMessage) {
        try {
            return RepoResult.ok(db.runInTransaction(body));
        } catch (BusinessException e) {
            return RepoResult.error(e.code, e.getMessage());
        } catch (IllegalArgumentException e) {
            return RepoResult.error(RepoResult.Code.VALIDATION, e.getMessage());
        } catch (SQLiteConstraintException e) {
            Log.w(TAG, "Constraint failed", e);
            return RepoResult.error(RepoResult.Code.CONFLICT,
                    constraintMessage != null ? constraintMessage
                            : "This change conflicts with existing records and was not saved.");
        } catch (RuntimeException e) {
            Log.e(TAG, "Database error", e);
            return RepoResult.error(RepoResult.Code.ERROR,
                    "Could not save. Nothing was changed. (" + e.getClass().getSimpleName() + ")");
        }
    }

    /** Adds an audit-trail row. Call inside the same transaction as the change. */
    protected void audit(String entityType, long entityId, AuditAction action, String summary) {
        AuditLog log = new AuditLog();
        log.entityType = entityType;
        log.entityId = entityId;
        log.action = action;
        log.summary = summary;
        log.createdAt = System.currentTimeMillis();
        db.auditLogDao().insert(log);
    }

    protected static long now() {
        return System.currentTimeMillis();
    }

    protected static long todayEpochDay() {
        return LocalDate.now().toEpochDay();
    }

    protected static String trimToNull(String s) {
        if (s == null) return null;
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }

    protected static String trimToEmpty(String s) {
        return s == null ? "" : s.trim();
    }

    protected static void require(boolean condition, String message) {
        if (!condition) {
            throw BusinessException.validation(message);
        }
    }
}
