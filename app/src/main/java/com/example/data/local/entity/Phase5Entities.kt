package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "customer_notes",
    indices = [Index(value = ["customerKey"], unique = true)]
)
data class CustomerNoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val customerKey: String, // Sanitized phone if available, else normalized lowercase name
    val displayName: String = "",
    val phoneNumber: String = "",
    val note: String,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "saving_goals",
    indices = [Index("targetDate")]
)
data class SavingGoalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val targetAmount: Long,
    val currentAmount: Long = 0L,
    val targetDate: Long? = null,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "category_budgets",
    indices = [Index(value = ["categoryId", "monthKey"], unique = true), Index("monthKey")]
)
data class CategoryBudgetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val categoryId: Long,
    val monthKey: String, // yyyy-MM
    val limitAmount: Long,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "recurring_bills",
    indices = [Index("dueDayOfMonth"), Index("isActive")]
)
data class RecurringBillEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val amount: Long,
    val dueDayOfMonth: Int, // 1..31
    val categoryId: Long? = null,
    val lastPaidMonthKey: String = "", // yyyy-MM when paid
    val note: String = "",
    val isActive: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)
