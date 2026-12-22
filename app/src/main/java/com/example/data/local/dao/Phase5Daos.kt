package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.entity.CategoryBudgetEntity
import com.example.data.local.entity.CustomerNoteEntity
import com.example.data.local.entity.RecurringBillEntity
import com.example.data.local.entity.SavingGoalEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CustomerNoteDao {
    @Query("SELECT * FROM customer_notes ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<CustomerNoteEntity>>

    @Query("SELECT * FROM customer_notes ORDER BY updatedAt DESC")
    suspend fun getAllOnce(): List<CustomerNoteEntity>

    @Query("SELECT * FROM customer_notes WHERE customerKey = :key LIMIT 1")
    suspend fun getByKey(key: String): CustomerNoteEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(note: CustomerNoteEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(notes: List<CustomerNoteEntity>)

    @Query("DELETE FROM customer_notes WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM customer_notes")
    suspend fun deleteAll()
}

@Dao
interface SavingGoalDao {
    @Query("SELECT * FROM saving_goals ORDER BY updatedAt DESC, id DESC")
    fun observeAll(): Flow<List<SavingGoalEntity>>

    @Query("SELECT * FROM saving_goals ORDER BY updatedAt DESC")
    suspend fun getAllOnce(): List<SavingGoalEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(goal: SavingGoalEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(goals: List<SavingGoalEntity>)

    @Update
    suspend fun update(goal: SavingGoalEntity)

    @Query("DELETE FROM saving_goals WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM saving_goals")
    suspend fun deleteAll()
}

@Dao
interface CategoryBudgetDao {
    @Query("SELECT * FROM category_budgets ORDER BY monthKey DESC, categoryId ASC")
    fun observeAll(): Flow<List<CategoryBudgetEntity>>

    @Query("SELECT * FROM category_budgets ORDER BY monthKey DESC")
    suspend fun getAllOnce(): List<CategoryBudgetEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(budget: CategoryBudgetEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(budgets: List<CategoryBudgetEntity>)

    @Query("DELETE FROM category_budgets WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM category_budgets")
    suspend fun deleteAll()
}

@Dao
interface RecurringBillDao {
    @Query("SELECT * FROM recurring_bills ORDER BY dueDayOfMonth ASC, name ASC")
    fun observeAll(): Flow<List<RecurringBillEntity>>

    @Query("SELECT * FROM recurring_bills ORDER BY dueDayOfMonth ASC")
    suspend fun getAllOnce(): List<RecurringBillEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(bill: RecurringBillEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(bills: List<RecurringBillEntity>)

    @Update
    suspend fun update(bill: RecurringBillEntity)

    @Query("UPDATE recurring_bills SET lastPaidMonthKey = :monthKey WHERE id = :id")
    suspend fun markPaidForMonth(id: Long, monthKey: String)

    @Query("DELETE FROM recurring_bills WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM recurring_bills")
    suspend fun deleteAll()
}
