package com.example.ui.state

import com.example.data.local.entity.AccountEntity
import com.example.data.local.entity.ActivityLogEntity
import com.example.data.local.entity.CategoryBudgetEntity
import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.CustomerNoteEntity
import com.example.data.local.entity.DebtEntity
import com.example.data.local.entity.DebtPaymentEntity
import com.example.data.local.entity.GamificationEventEntity
import com.example.data.local.entity.GamificationProfileEntity
import com.example.data.local.entity.HabitEntity
import com.example.data.local.entity.HabitLogEntity
import com.example.data.local.entity.InvestmentEntity
import com.example.data.local.entity.JournalEntryEntity
import com.example.data.local.entity.MoodLogEntity
import com.example.data.local.entity.NotificationTxDraftEntity
import com.example.data.local.entity.PulsaCostHistoryEntity
import com.example.data.local.entity.PulsaTransactionEntity
import com.example.data.local.entity.RecurringBillEntity
import com.example.data.local.entity.SavingGoalEntity
import com.example.data.local.entity.ScheduleEntity
import com.example.data.local.entity.TransactionEntity
import com.example.data.local.entity.TransferPresetEntity
import com.example.data.preferences.UserPreferences
import com.example.domain.usecase.BalanceSummary

data class FinanceSnapshot(
    val accounts: List<AccountEntity> = emptyList(),
    val categories: List<CategoryEntity> = emptyList(),
    val transactions: List<TransactionEntity> = emptyList(),
    val pulsaTransactions: List<PulsaTransactionEntity> = emptyList(),
    val debts: List<DebtEntity> = emptyList(),
    val debtPayments: List<DebtPaymentEntity> = emptyList(),
    val investments: List<InvestmentEntity> = emptyList(),
    val customerNotes: List<CustomerNoteEntity> = emptyList(),
    val savingGoals: List<SavingGoalEntity> = emptyList(),
    val categoryBudgets: List<CategoryBudgetEntity> = emptyList(),
    val recurringBills: List<RecurringBillEntity> = emptyList(),
    val pulsaCostHistory: List<PulsaCostHistoryEntity> = emptyList(),
    val notificationDrafts: List<NotificationTxDraftEntity> = emptyList(),
    val transferPresets: List<TransferPresetEntity> = emptyList(),
    val balances: BalanceSummary = BalanceSummary()
)

data class LifeSnapshot(
    val moods: List<MoodLogEntity> = emptyList(),
    val latestMoodToday: MoodLogEntity? = null,
    val activities: List<ActivityLogEntity> = emptyList(),
    val schedules: List<ScheduleEntity> = emptyList(),
    val upcomingSchedules: List<ScheduleEntity> = emptyList(),
    val habits: List<HabitEntity> = emptyList(),
    val habitLogs: List<HabitLogEntity> = emptyList(),
    val journals: List<JournalEntryEntity> = emptyList()
)

data class GamificationSnapshot(
    val profile: GamificationProfileEntity = GamificationProfileEntity(),
    val events: List<GamificationEventEntity> = emptyList()
)

data class MainUiState(
    val finance: FinanceSnapshot = FinanceSnapshot(),
    val life: LifeSnapshot = LifeSnapshot(),
    val gamification: GamificationSnapshot = GamificationSnapshot(),
    val prefs: UserPreferences = UserPreferences(),
    val isLoaded: Boolean = false
)
