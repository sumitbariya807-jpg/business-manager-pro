package com.businessmanager.data.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import com.businessmanager.data.entity.BusinessProfile;

@Dao
public interface BusinessProfileDao {

    @Query("SELECT * FROM business_profile WHERE id = 1 LIMIT 1")
    LiveData<BusinessProfile> observe();

    @Query("SELECT * FROM business_profile WHERE id = 1 LIMIT 1")
    BusinessProfile getNow();

    /** The row always exists (created with the database), so REPLACE acts as a save. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void save(BusinessProfile profile);
}
