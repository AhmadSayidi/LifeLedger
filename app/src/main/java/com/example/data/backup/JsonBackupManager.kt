package com.example.data.backup

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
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
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class BackupPayload(
    val schemaVersion: Int = 1,
    val appName: String = "LifeLedger",
    val exportedAt: Long = System.currentTimeMillis(),
    val accounts: List<AccountEntity> = emptyList(),
    val categories: List<CategoryEntity> = emptyList(),
    val transactions: List<TransactionEntity> = emptyList(),
    val pulsaTransactions: List<PulsaTransactionEntity> = emptyList(),
    val debts: List<DebtEntity> = emptyList(),
    val debtPayments: List<com.example.data.local.entity.DebtPaymentEntity> = emptyList(),
    val investments: List<InvestmentEntity> = emptyList(),
    val moodLogs: List<MoodLogEntity> = emptyList(),
    val activityLogs: List<ActivityLogEntity> = emptyList(),
    val schedules: List<ScheduleEntity> = emptyList(),
    val habits: List<HabitEntity> = emptyList(),
    val habitLogs: List<HabitLogEntity> = emptyList(),
    val journalEntries: List<JournalEntryEntity> = emptyList(),
    val customerNotes: List<com.example.data.local.entity.CustomerNoteEntity> = emptyList(),
    val savingGoals: List<com.example.data.local.entity.SavingGoalEntity> = emptyList(),
    val categoryBudgets: List<com.example.data.local.entity.CategoryBudgetEntity> = emptyList(),
    val recurringBills: List<com.example.data.local.entity.RecurringBillEntity> = emptyList()
)

data class BackupSummary(
    val accountCount: Int,
    val transactionCount: Int,
    val pulsaCount: Int,
    val totalRecords: Int
)

class JsonBackupManager(
    private val context: Context,
    private val db: AppDatabase
) {
    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val adapter = moshi.adapter(BackupPayload::class.java).indent("  ")

    suspend fun buildBackupJson(): Pair<String, BackupSummary> = withContext(Dispatchers.IO) {
        val payload = BackupPayload(
            accounts = db.accountDao().getAllAccountsOnce(),
            categories = db.categoryDao().getAllCategoriesOnce(),
            transactions = db.transactionDao().getAllOnce(),
            pulsaTransactions = db.pulsaTransactionDao().getAllOnce(),
            debts = db.debtDao().getAllOnce(),
            debtPayments = db.debtPaymentDao().getAllOnce(),
            investments = db.investmentDao().getAllOnce(),
            moodLogs = db.moodLogDao().getAllOnce(),
            activityLogs = db.activityLogDao().getAllOnce(),
            schedules = db.scheduleDao().getAllOnce(),
            habits = db.habitDao().getAllHabitsOnce(),
            habitLogs = db.habitDao().getAllLogsOnce(),
            journalEntries = db.journalDao().getAllOnce(),
            customerNotes = db.customerNoteDao().getAllOnce(),
            savingGoals = db.savingGoalDao().getAllOnce(),
            categoryBudgets = db.categoryBudgetDao().getAllOnce(),
            recurringBills = db.recurringBillDao().getAllOnce()
        )
        val json = adapter.toJson(payload)
        val summary = BackupSummary(
            accountCount = payload.accounts.size,
            transactionCount = payload.transactions.size,
            pulsaCount = payload.pulsaTransactions.size,
            totalRecords = payload.accounts.size +
                payload.categories.size +
                payload.transactions.size +
                payload.pulsaTransactions.size +
                payload.debts.size +
                payload.investments.size +
                payload.moodLogs.size +
                payload.activityLogs.size +
                payload.schedules.size +
                payload.habits.size +
                payload.habitLogs.size +
                payload.journalEntries.size +
                payload.customerNotes.size +
                payload.savingGoals.size +
                payload.categoryBudgets.size +
                payload.recurringBills.size
        )
        json to summary
    }

    suspend fun exportToUri(uri: Uri): Result<BackupSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val (json, summary) = buildBackupJson()
            context.contentResolver.openOutputStream(uri)?.use { stream ->
                stream.write(json.toByteArray(Charsets.UTF_8))
                stream.flush()
            } ?: error("Tidak dapat menulis file backup.")
            summary
        }
    }

    suspend fun restoreFromUri(uri: Uri): Result<BackupSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val json = context.contentResolver.openInputStream(uri)?.use { stream ->
                stream.bufferedReader(Charsets.UTF_8).readText()
            } ?: error("Tidak dapat membaca file backup.")

            val payload = adapter.fromJson(json)
                ?: error("Format JSON backup LifeLedger tidak valid.")

            db.withTransaction {
                // Delete child tables before parent tables to respect foreign keys
                db.transactionDao().deleteAll()
                db.pulsaTransactionDao().deleteAll()
                db.debtPaymentDao().deleteAll()
                db.debtDao().deleteAll()
                db.investmentDao().deleteAll()
                db.habitDao().deleteAllLogs()
                db.habitDao().deleteAllHabits()
                db.moodLogDao().deleteAll()
                db.activityLogDao().deleteAll()
                db.scheduleDao().deleteAll()
                db.journalDao().deleteAll()
                db.customerNoteDao().deleteAll()
                db.savingGoalDao().deleteAll()
                db.categoryBudgetDao().deleteAll()
                db.recurringBillDao().deleteAll()
                db.categoryDao().deleteAll()
                db.accountDao().deleteAll()

                // Insert parents first
                if (payload.accounts.isNotEmpty()) db.accountDao().insertAll(payload.accounts)
                if (payload.categories.isNotEmpty()) db.categoryDao().insertAll(payload.categories)
                if (payload.transactions.isNotEmpty()) db.transactionDao().insertAll(payload.transactions)
                if (payload.pulsaTransactions.isNotEmpty()) db.pulsaTransactionDao().insertAllReplace(payload.pulsaTransactions)
                if (payload.debts.isNotEmpty()) db.debtDao().insertAll(payload.debts)
                if (payload.debtPayments.isNotEmpty()) db.debtPaymentDao().insertAll(payload.debtPayments)
                if (payload.investments.isNotEmpty()) db.investmentDao().insertAll(payload.investments)
                if (payload.moodLogs.isNotEmpty()) db.moodLogDao().insertAll(payload.moodLogs)
                if (payload.activityLogs.isNotEmpty()) db.activityLogDao().insertAll(payload.activityLogs)
                if (payload.schedules.isNotEmpty()) db.scheduleDao().insertAll(payload.schedules)
                if (payload.habits.isNotEmpty()) db.habitDao().insertHabits(payload.habits)
                if (payload.habitLogs.isNotEmpty()) db.habitDao().insertLogs(payload.habitLogs)
                if (payload.journalEntries.isNotEmpty()) db.journalDao().insertAll(payload.journalEntries)
                if (payload.customerNotes.isNotEmpty()) db.customerNoteDao().insertAll(payload.customerNotes)
                if (payload.savingGoals.isNotEmpty()) db.savingGoalDao().insertAll(payload.savingGoals)
                if (payload.categoryBudgets.isNotEmpty()) db.categoryBudgetDao().insertAll(payload.categoryBudgets)
                if (payload.recurringBills.isNotEmpty()) db.recurringBillDao().insertAll(payload.recurringBills)
            }

            BackupSummary(
                accountCount = payload.accounts.size,
                transactionCount = payload.transactions.size,
                pulsaCount = payload.pulsaTransactions.size,
                totalRecords = payload.accounts.size +
                    payload.categories.size +
                    payload.transactions.size +
                    payload.pulsaTransactions.size +
                    payload.debts.size +
                    payload.investments.size +
                    payload.moodLogs.size +
                    payload.activityLogs.size +
                    payload.schedules.size +
                    payload.habits.size +
                    payload.habitLogs.size +
                    payload.journalEntries.size +
                    payload.customerNotes.size +
                    payload.savingGoals.size +
                    payload.categoryBudgets.size +
                    payload.recurringBills.size
            )
        }
    }
}
