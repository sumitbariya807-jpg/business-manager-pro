package com.businessmanager.data.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Update;

import com.businessmanager.data.entity.Expense;
import com.businessmanager.data.model.CategoryTotal;

import java.util.List;

@Dao
public interface ExpenseDao {

    @Insert
    long insert(Expense expense);

    @Update
    int update(Expense expense);

    @Delete
    int delete(Expense expense);

    @Query("SELECT * FROM expenses WHERE id = :id")
    Expense getById(long id);

    @Query("SELECT * FROM expenses WHERE expense_date BETWEEN :fromDay AND :toDay "
            + "AND (:category = '' OR category = :category) "
            + "AND (:query = '' OR title LIKE '%' || :query || '%' OR vendor_name LIKE '%' || :query || '%') "
            + "ORDER BY expense_date DESC, id DESC")
    LiveData<List<Expense>> observeList(long fromDay, long toDay, String category, String query);

    @Query("SELECT * FROM expenses WHERE expense_date BETWEEN :fromDay AND :toDay "
            + "ORDER BY expense_date DESC, id DESC LIMIT :limit")
    List<Expense> getRecent(long fromDay, long toDay, int limit);

    @Query("SELECT COALESCE(SUM(amount_paise), 0) FROM expenses WHERE expense_date BETWEEN :fromDay AND :toDay")
    long total(long fromDay, long toDay);

    @Query("SELECT category AS category, SUM(amount_paise) AS totalPaise FROM expenses "
            + "WHERE expense_date BETWEEN :fromDay AND :toDay GROUP BY category ORDER BY totalPaise DESC")
    List<CategoryTotal> totalsByCategory(long fromDay, long toDay);

    // ---- Phase 8+ ----

    @Query("SELECT * FROM expenses WHERE expense_date BETWEEN :fromDay AND :toDay ORDER BY expense_date, id")
    List<Expense> getBetween(long fromDay, long toDay);

    @Query("SELECT COALESCE(SUM(amount_paise), 0) FROM expenses WHERE expense_date BETWEEN :fromDay AND :toDay "
            + "AND category = :category")
    long totalForCategory(long fromDay, long toDay, String category);
}
