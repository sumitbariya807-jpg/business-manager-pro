package com.businessmanager.data.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Update;

import com.businessmanager.data.entity.AppSettings;

@Dao
public interface AppSettingsDao {

    /** Observed by the UI; emits again automatically whenever settings change. */
    @Query("SELECT * FROM app_settings WHERE id = 1 LIMIT 1")
    LiveData<AppSettings> observe();

    /** Synchronous read. Call only from a background thread. */
    @Query("SELECT * FROM app_settings WHERE id = 1 LIMIT 1")
    AppSettings getNow();

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    void insertIfMissing(AppSettings settings);

    @Update
    int update(AppSettings settings);

    @Query("UPDATE app_settings SET next_quotation_seq = next_quotation_seq + 1 WHERE id = 1")
    void incrementQuotationSeq();

    @Query("UPDATE app_settings SET next_invoice_seq = next_invoice_seq + 1 WHERE id = 1")
    void incrementInvoiceSeq();

    @Query("UPDATE app_settings SET next_receipt_seq = next_receipt_seq + 1 WHERE id = 1")
    void incrementReceiptSeq();
}
