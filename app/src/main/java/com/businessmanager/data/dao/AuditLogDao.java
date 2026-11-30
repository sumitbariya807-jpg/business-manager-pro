package com.businessmanager.data.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;

import com.businessmanager.data.entity.AuditLog;

import java.util.List;

/** Insert-only: there is deliberately no update or delete method. */
@Dao
public interface AuditLogDao {

    @Insert
    long insert(AuditLog log);

    @Query("SELECT * FROM audit_log WHERE entity_type = :entityType AND entity_id = :entityId ORDER BY created_at DESC, id DESC")
    LiveData<List<AuditLog>> observeFor(String entityType, long entityId);

    @Query("SELECT * FROM audit_log ORDER BY created_at DESC, id DESC LIMIT :limit")
    LiveData<List<AuditLog>> observeRecent(int limit);

    @Query("SELECT COUNT(*) FROM audit_log")
    int count();
}
