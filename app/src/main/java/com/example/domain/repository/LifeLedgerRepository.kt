package com.example.domain.repository

import androidx.room.withTransaction
import com.example.core.model.DebtStatus
import com.example.core.util.todayIsoDate
import com.example.data.local.db.AppDatabase
import com.example.data.local.entity.AccountEntity
import com.example.data.local.entity.ActivityLogEntity
import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.DebtEntity
import com.example.data.local.entity.HabitEntity
import com.example.data.local.entity.HabitLogEntity
import com.example.data.local.entity.InvestmentEntity
import com.example.data.local.entity.JournalEntryEntity
import com.example.data.local.entity.MoodLogEntity
import com.example.data.local.entity.PulsaTransactionEntity
import com.example.data.local.entity.ScheduleEntity
import com.example.data.local.entity.TransactionEntity
import com.example.domain.usecase.HabitStreakCalculator
import kotlinx.coroutines.flow.Flow

class LifeLedgerRepository(private val db: AppDatabase) {

    // --- Accounts ---
    val activeAccounts: Flow<List<AccountEntity>> = db.accountDao().observeActiveAccounts()
    suspend fun saveAccount(account: AccountEntity): Long =
        if (account.id == 0L) db.accountDao().insert(account)
        else {
            db.accountDao().update(account.copy(updatedAt = System.currentTimeMillis()))
            account.id
        }
    suspend fun deleteOrArchiveAccount(id: Long) = db.accountDao().archiveById(id)

    // --- Categories ---
    val activeCategories: Flow<List<CategoryEntity>> = db.categoryDao().observeActiveCategories()
    suspend fun saveCategory(category: CategoryEntity): Long =
        if (category.id == 0L) db.categoryDao().insert(category)
        else {
            db.categoryDao().update(category)
            category.id
        }
    suspend fun deleteOrArchiveCategory(id: Long) = db.categoryDao().archiveById(id)

    // --- Transactions ---
    val allTransactions: Flow<List<TransactionEntity>> = db.transactionDao().observeAll()
    fun recentTransactions(limit: Int = 5): Flow<List<TransactionEntity>> = db.transactionDao().observeRecent(limit)
    suspend fun saveTransaction(tx: TransactionEntity): Long =
        if (tx.id == 0L) db.transactionDao().insert(tx)
        else {
            db.transactionDao().update(tx)
            tx.id
        }
    suspend fun deleteTransaction(id: Long) = db.transactionDao().deleteById(id)

    // --- Bisnis Pulsa ---
    val allPulsaTransactions: Flow<List<PulsaTransactionEntity>> = db.pulsaTransactionDao().observeAll()
    suspend fun savePulsaTransaction(item: PulsaTransactionEntity): Long =
        if (item.id == 0L) db.pulsaTransactionDao().insert(item)
        else {
            db.pulsaTransactionDao().update(item)
            item.id
        }
    suspend fun deletePulsaTransaction(id: Long) = db.pulsaTransactionDao().deleteById(id)

    // --- Hutang & Piutang ---
    val allDebts: Flow<List<DebtEntity>> = db.debtDao().observeAll()
    suspend fun saveDebt(debt: DebtEntity): Long =
        if (debt.id == 0L) db.debtDao().insert(debt)
        else {
            db.debtDao().update(debt.copy(updatedAt = System.currentTimeMillis()))
            debt.id
        }
    suspend fun recordDebtPayment(debt: DebtEntity, paymentAmount: Long) {
        val newPaid = (debt.paidAmount + paymentAmount).coerceIn(0L, debt.principalAmount)
        val newStatus = when {
            newPaid >= debt.principalAmount -> DebtStatus.LUNAS
            newPaid > 0L -> DebtStatus.SEBAGIAN
            else -> DebtStatus.BELUM_LUNAS
        }
        db.debtDao().update(debt.copy(paidAmount = newPaid, status = newStatus, updatedAt = System.currentTimeMillis()))
    }
    suspend fun deleteDebt(id: Long) = db.debtDao().deleteById(id)

    // --- Investasi ---
    val allInvestments: Flow<List<InvestmentEntity>> = db.investmentDao().observeAll()
    suspend fun saveInvestment(item: InvestmentEntity): Long =
        if (item.id == 0L) db.investmentDao().insert(item)
        else {
            db.investmentDao().update(item.copy(updatedAt = System.currentTimeMillis()))
            item.id
        }
    suspend fun deleteInvestment(id: Long) = db.investmentDao().deleteById(id)

    // --- Mood ---
    val allMoods: Flow<List<MoodLogEntity>> = db.moodLogDao().observeAll()
    fun latestMoodToday(): Flow<MoodLogEntity?> = db.moodLogDao().observeLatestForDate(todayIsoDate())
    suspend fun addMood(mood: MoodLogEntity): Long = db.moodLogDao().insert(mood)
    suspend fun deleteMood(id: Long) = db.moodLogDao().deleteById(id)

    // --- Log Aktivitas ---
    val allActivities: Flow<List<ActivityLogEntity>> = db.activityLogDao().observeAll()
    suspend fun addActivity(activity: ActivityLogEntity): Long = db.activityLogDao().insert(activity)
    suspend fun deleteActivity(id: Long) = db.activityLogDao().deleteById(id)

    // --- Jadwal ---
    val allSchedules: Flow<List<ScheduleEntity>> = db.scheduleDao().observeAll()
    fun upcomingSchedules(limit: Int = 3): Flow<List<ScheduleEntity>> = db.scheduleDao().observeUpcoming(limit)
    suspend fun saveSchedule(schedule: ScheduleEntity): Long =
        if (schedule.id == 0L) db.scheduleDao().insert(schedule)
        else {
            db.scheduleDao().update(schedule)
            schedule.id
        }
    suspend fun toggleScheduleCompleted(id: Long, completed: Boolean) = db.scheduleDao().setCompleted(id, completed)
    suspend fun deleteSchedule(id: Long) = db.scheduleDao().deleteById(id)

    // --- Habits & Streaks ---
    val activeHabits: Flow<List<HabitEntity>> = db.habitDao().observeActiveHabits()
    val allHabitLogs: Flow<List<HabitLogEntity>> = db.habitDao().observeAllLogs()
    suspend fun saveHabit(habit: HabitEntity): Long =
        if (habit.id == 0L) db.habitDao().insertHabit(habit)
        else {
            db.habitDao().updateHabit(habit)
            habit.id
        }
    suspend fun deleteHabit(id: Long) = db.habitDao().deleteHabitById(id)

    private suspend fun recalculateHabitStreakLocked(habitId: Long) {
        val logs = db.habitDao().getProtectedLogsForHabit(habitId)
        val completed = logs.filter { it.completed }.map { it.logDate }.toSet()
        val frozen = logs.filter { it.isFrozen && !it.completed }.map { it.logDate }.toSet()
        val streak = HabitStreakCalculator.compute(completed, frozen, todayIsoDate())
        db.habitDao().updateStreaks(habitId, streak.currentStreak, streak.bestStreak)
    }

    suspend fun toggleHabitForDate(habitId: Long, isoDate: String = todayIsoDate()) {
        db.withTransaction {
            val habit = db.habitDao().getHabitById(habitId)
            val existing = db.habitDao().getLogForDate(habitId, isoDate)
            when {
                existing == null -> {
                    db.habitDao().insertLog(HabitLogEntity(habitId = habitId, logDate = isoDate, completed = true, isFrozen = false))
                }
                existing.completed -> {
                    db.habitDao().deleteLog(habitId, isoDate)
                }
                existing.isFrozen -> {
                    // Switching from frozen to completed refunds the freeze token
                    db.habitDao().insertLog(existing.copy(completed = true, isFrozen = false))
                    if (habit != null) {
                        db.habitDao().updateFreezeTokens(
                            habitId = habitId,
                            freezeCount = (habit.freezeCount + 1).coerceAtMost(5),
                            freezeUsedCount = (habit.freezeUsedCount - 1).coerceAtLeast(0)
                        )
                    }
                }
            }
            recalculateHabitStreakLocked(habitId)
        }
    }

    suspend fun toggleFreezeForDate(habitId: Long, isoDate: String): Boolean {
        return db.withTransaction {
            val habit = db.habitDao().getHabitById(habitId) ?: return@withTransaction false
            val existing = db.habitDao().getLogForDate(habitId, isoDate)
            when {
                existing != null && existing.isFrozen -> {
                    db.habitDao().deleteLog(habitId, isoDate)
                    db.habitDao().updateFreezeTokens(
                        habitId = habitId,
                        freezeCount = (habit.freezeCount + 1).coerceAtMost(5),
                        freezeUsedCount = (habit.freezeUsedCount - 1).coerceAtLeast(0)
                    )
                    recalculateHabitStreakLocked(habitId)
                    true
                }
                existing != null && existing.completed -> {
                    false // Completed day does not need a freeze
                }
                habit.freezeCount <= 0 -> {
                    false
                }
                else -> {
                    db.habitDao().insertLog(
                        HabitLogEntity(
                            habitId = habitId,
                            logDate = isoDate,
                            completed = false,
                            isFrozen = true
                        )
                    )
                    db.habitDao().updateFreezeTokens(
                        habitId = habitId,
                        freezeCount = (habit.freezeCount - 1).coerceAtLeast(0),
                        freezeUsedCount = habit.freezeUsedCount + 1
                    )
                    recalculateHabitStreakLocked(habitId)
                    true
                }
            }
        }
    }

    suspend fun addFreezeToken(habitId: Long) {
        db.withTransaction {
            val habit = db.habitDao().getHabitById(habitId) ?: return@withTransaction
            val next = (habit.freezeCount + 1).coerceAtMost(5)
            db.habitDao().updateFreezeTokens(habitId, next, habit.freezeUsedCount)
        }
    }

    // --- Jurnal ---
    val allJournalEntries: Flow<List<JournalEntryEntity>> = db.journalDao().observeAll()
    fun observeJournalByDate(isoDate: String): Flow<JournalEntryEntity?> = db.journalDao().observeByDate(isoDate)
    suspend fun saveJournalEntry(entry: JournalEntryEntity): Long =
        db.journalDao().upsert(entry.copy(updatedAt = System.currentTimeMillis()))
    suspend fun deleteJournalEntry(id: Long) = db.journalDao().deleteById(id)
}
