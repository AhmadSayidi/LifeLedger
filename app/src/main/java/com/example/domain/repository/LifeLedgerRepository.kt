package com.example.domain.repository

import androidx.room.withTransaction
import com.example.core.model.DebtDirection
import com.example.core.model.DebtStatus
import com.example.core.model.TransactionType
import com.example.core.util.sanitizeIndonesianPhone
import com.example.core.util.todayIsoDate
import com.example.data.local.db.AppDatabase
import com.example.data.local.entity.AccountEntity
import com.example.data.local.entity.ActivityLogEntity
import com.example.data.local.entity.CategoryBudgetEntity
import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.CustomerNoteEntity
import com.example.data.local.entity.DebtEntity
import com.example.data.local.entity.DebtPaymentEntity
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
import com.example.data.local.entity.buildPulsaProductKey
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
    suspend fun getAllPulsaExternalIds(): Set<String> =
        db.pulsaTransactionDao().getAllExternalIds().toSet()

    suspend fun savePulsaTransaction(item: PulsaTransactionEntity): Long = db.withTransaction {
        recordPulsaCostChangeLocked(item, source = "MANUAL")
        if (item.id == 0L) db.pulsaTransactionDao().insert(item)
        else {
            db.pulsaTransactionDao().update(item)
            item.id
        }
    }

    suspend fun importPulsaBatch(items: List<PulsaTransactionEntity>): Int = db.withTransaction {
        if (items.isEmpty()) return@withTransaction 0
        items.forEach { recordPulsaCostChangeLocked(it, source = "EXCEL") }
        db.pulsaTransactionDao().insertAllIgnoreDuplicates(items).count { it != -1L }
    }

    private suspend fun recordPulsaCostChangeLocked(
        item: PulsaTransactionEntity,
        source: String
    ) {
        val newCost = item.costPrice ?: return
        if (newCost <= 0L) return
        val key = buildPulsaProductKey(item.provider, item.product, item.nominal)
        if (key == "||") return
        val latestHistory = db.pulsaCostHistoryDao().getLatestForKey(key)
        val previousCost = latestHistory?.newCost ?: run {
            db.pulsaTransactionDao().getAllOnce()
                .firstOrNull {
                    it.id != item.id &&
                        it.costPrice != null &&
                        it.costPrice > 0L &&
                        buildPulsaProductKey(it.provider, it.product, it.nominal) == key
                }?.costPrice
        }
        if (previousCost != null && previousCost != newCost) {
            db.pulsaCostHistoryDao().insert(
                PulsaCostHistoryEntity(
                    productKey = key,
                    product = item.product,
                    provider = item.provider,
                    nominal = item.nominal,
                    oldCost = previousCost,
                    newCost = newCost,
                    diffAmount = newCost - previousCost,
                    source = source,
                    recordedAt = System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun updatePulsaSellPrices(updates: List<PulsaTransactionEntity>) {
        if (updates.isEmpty()) return
        db.pulsaTransactionDao().updateAll(updates.map { it.copy(isPricePending = false) })
    }

    /**
     * Switches a Pulsa transaction's status between Sukses, Pending, and Gagal.
     * - Changing to Gagal automatically refunds modal (costPrice ?: price) into the chosen Business account once.
     * - Changing back from Gagal to Sukses/Pending removes the linked refund transaction so balances stay exact.
     */
    suspend fun changePulsaStatus(
        pulsaId: Long,
        newStatus: String,
        refundAccountId: Long?
    ): String = db.withTransaction {
        val current = db.pulsaTransactionDao().getById(pulsaId) ?: return@withTransaction "Transaksi tidak ditemukan."
        val targetNorm = newStatus.trim()
        val wasFailed = current.status.equals("Gagal", ignoreCase = true)
        val isNowFailed = targetNorm.equals("Gagal", ignoreCase = true)

        if (isNowFailed) {
            var refunded = current.isRefunded
            var refundTxId = current.refundTransactionId
            val targetAcc = refundAccountId ?: current.accountId
            val refundAmount = current.costPrice ?: current.price
            if (!refunded && targetAcc != null && refundAmount > 0L) {
                refundTxId = db.transactionDao().insert(
                    TransactionEntity(
                        type = TransactionType.PEMASUKAN,
                        amount = refundAmount,
                        accountId = targetAcc,
                        title = "Refund Modal Pulsa (${current.product})",
                        note = "Auto-refund transaksi Gagal ID: ${current.externalId}",
                        occurredAt = System.currentTimeMillis()
                    )
                )
                refunded = true
            }
            db.pulsaTransactionDao().update(
                current.copy(
                    status = "Gagal",
                    isRefunded = refunded,
                    refundTransactionId = refundTxId,
                    accountId = targetAcc ?: current.accountId
                )
            )
            if (refunded && refundTxId != null) "Status Gagal — modal direfund ke rekening Bisnis."
            else "Status diubah ke Gagal."
        } else {
            // Reversing from Gagal removes the auto-refund entry to keep balance accurate
            if (wasFailed && current.refundTransactionId != null) {
                db.transactionDao().deleteById(current.refundTransactionId)
            }
            db.pulsaTransactionDao().update(
                current.copy(
                    status = targetNorm,
                    isRefunded = false,
                    refundTransactionId = null
                )
            )
            "Status diubah ke $targetNorm."
        }
    }

    /**
     * Full edit of a Pulsa transaction. Keeps linked refund transaction in transactions table
     * accurate if status is/was Gagal or if modal/price changed while Gagal.
     */
    suspend fun updatePulsaDetail(
        updated: PulsaTransactionEntity,
        refundAccountId: Long? = updated.accountId
    ): String = db.withTransaction {
        val current = db.pulsaTransactionDao().getById(updated.id)
            ?: return@withTransaction "Transaksi pulsa tidak ditemukan."

        val wasFailed = current.status.equals("Gagal", ignoreCase = true)
        val isNowFailed = updated.status.equals("Gagal", ignoreCase = true)
        val modalAmount = updated.costPrice ?: updated.price
        val targetAcc = refundAccountId ?: updated.accountId ?: current.accountId

        var isRefunded = current.isRefunded
        var refundTxId = current.refundTransactionId

        if (isNowFailed) {
            if (refundTxId != null) {
                val existingTx = db.transactionDao().getById(refundTxId)
                if (existingTx != null) {
                    db.transactionDao().update(
                        existingTx.copy(
                            amount = modalAmount.coerceAtLeast(0L),
                            accountId = targetAcc ?: existingTx.accountId,
                            title = "Refund Modal Pulsa (${updated.product})",
                            note = "Auto-refund transaksi Gagal ID: ${updated.externalId}"
                        )
                    )
                    isRefunded = true
                } else {
                    refundTxId = null
                    isRefunded = false
                }
            }
            if (!isRefunded && targetAcc != null && modalAmount > 0L) {
                refundTxId = db.transactionDao().insert(
                    TransactionEntity(
                        type = TransactionType.PEMASUKAN,
                        amount = modalAmount,
                        accountId = targetAcc,
                        title = "Refund Modal Pulsa (${updated.product})",
                        note = "Auto-refund transaksi Gagal ID: ${updated.externalId}",
                        occurredAt = System.currentTimeMillis()
                    )
                )
                isRefunded = true
            }
        } else if (wasFailed && refundTxId != null) {
            db.transactionDao().deleteById(refundTxId)
            refundTxId = null
            isRefunded = false
        }

        val oldModal = current.costPrice
        val newModal = updated.costPrice
        if (oldModal != null && newModal != null && oldModal > 0L && newModal > 0L && oldModal != newModal) {
            val key = buildPulsaProductKey(updated.provider, updated.product, updated.nominal)
            db.pulsaCostHistoryDao().insert(
                PulsaCostHistoryEntity(
                    productKey = key,
                    product = updated.product,
                    provider = updated.provider,
                    nominal = updated.nominal,
                    oldCost = oldModal,
                    newCost = newModal,
                    diffAmount = newModal - oldModal,
                    source = "MANUAL",
                    recordedAt = System.currentTimeMillis()
                )
            )
        } else {
            recordPulsaCostChangeLocked(updated, source = "MANUAL")
        }

        db.pulsaTransactionDao().update(
            updated.copy(
                accountId = targetAcc,
                isPricePending = false,
                isRefunded = isRefunded,
                refundTransactionId = refundTxId
            )
        )
        "Transaksi pulsa diperbarui."
    }

    suspend fun deletePulsaTransaction(id: Long) = db.withTransaction {
        val existing = db.pulsaTransactionDao().getById(id)
        if (existing?.refundTransactionId != null) {
            db.transactionDao().deleteById(existing.refundTransactionId)
        }
        db.pulsaTransactionDao().deleteById(id)
    }

    // --- Hutang & Piutang + Riwayat Cicilan ---
    val allDebts: Flow<List<DebtEntity>> = db.debtDao().observeAll()
    val allDebtPayments: Flow<List<DebtPaymentEntity>> = db.debtPaymentDao().observeAll()

    suspend fun saveDebt(debt: DebtEntity): Long =
        if (debt.id == 0L) db.debtDao().insert(debt)
        else {
            db.debtDao().update(debt.copy(updatedAt = System.currentTimeMillis()))
            debt.id
        }

    suspend fun recordDebtPayment(
        debt: DebtEntity,
        paymentAmount: Long,
        accountId: Long? = debt.accountId,
        note: String = ""
    ) = db.withTransaction {
        if (paymentAmount <= 0L) return@withTransaction
        val appliedAmount = paymentAmount.coerceAtMost((debt.principalAmount - debt.paidAmount).coerceAtLeast(0L))
        if (appliedAmount <= 0L) return@withTransaction

        val newPaid = (debt.paidAmount + appliedAmount).coerceIn(0L, debt.principalAmount)
        val newStatus = when {
            newPaid >= debt.principalAmount -> DebtStatus.LUNAS
            newPaid > 0L -> DebtStatus.SEBAGIAN
            else -> DebtStatus.BELUM_LUNAS
        }

        val linkedTxId = accountId?.let { accId ->
            db.transactionDao().insert(
                TransactionEntity(
                    type = if (debt.direction == DebtDirection.PIUTANG) TransactionType.PEMASUKAN else TransactionType.PENGELUARAN,
                    amount = appliedAmount,
                    accountId = accId,
                    title = if (debt.direction == DebtDirection.PIUTANG) "Terima Cicilan (${debt.personName})" else "Bayar Hutang (${debt.personName})",
                    note = note.ifBlank { "Pembayaran ${debt.direction.label}" },
                    occurredAt = System.currentTimeMillis()
                )
            )
        }

        db.debtPaymentDao().insert(
            DebtPaymentEntity(
                debtId = debt.id,
                entryType = "PAYMENT",
                amount = appliedAmount,
                accountId = accountId,
                linkedTransactionId = linkedTxId,
                note = note.trim()
            )
        )
        db.debtDao().update(
            debt.copy(
                paidAmount = newPaid,
                status = newStatus,
                accountId = accountId ?: debt.accountId,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun addDebtPrincipal(
        debt: DebtEntity,
        extraAmount: Long,
        note: String = ""
    ) = db.withTransaction {
        if (extraAmount <= 0L) return@withTransaction
        val newPrincipal = debt.principalAmount + extraAmount
        val newStatus = when {
            debt.paidAmount >= newPrincipal -> DebtStatus.LUNAS
            debt.paidAmount > 0L -> DebtStatus.SEBAGIAN
            else -> DebtStatus.BELUM_LUNAS
        }
        db.debtPaymentDao().insert(
            DebtPaymentEntity(
                debtId = debt.id,
                entryType = "TOP_UP",
                amount = extraAmount,
                accountId = debt.accountId,
                linkedTransactionId = null,
                note = note.trim().ifBlank { "Penambahan nominal ${debt.direction.label.lowercase()}" }
            )
        )
        db.debtDao().update(
            debt.copy(
                principalAmount = newPrincipal,
                status = newStatus,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun updateDebtDetail(
        debt: DebtEntity,
        personName: String,
        principalAmount: Long,
        createdAt: Long,
        dueDate: Long?,
        note: String,
        phoneNumber: String
    ) = db.withTransaction {
        val cleanPrincipal = principalAmount.coerceAtLeast(1L)
        val cleanPaid = debt.paidAmount.coerceAtMost(cleanPrincipal)
        val newStatus = when {
            cleanPaid >= cleanPrincipal -> DebtStatus.LUNAS
            cleanPaid > 0L -> DebtStatus.SEBAGIAN
            else -> DebtStatus.BELUM_LUNAS
        }
        val cleanPhone = if (debt.direction == DebtDirection.PIUTANG) {
            sanitizeIndonesianPhone(phoneNumber)
        } else {
            ""
        }
        db.debtDao().update(
            debt.copy(
                personName = personName.trim(),
                principalAmount = cleanPrincipal,
                paidAmount = cleanPaid,
                status = newStatus,
                createdAt = createdAt,
                dueDate = dueDate,
                note = note.trim(),
                phoneNumber = cleanPhone,
                updatedAt = System.currentTimeMillis()
            )
        )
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

    // --- Mood (Maksimal 1 per tanggal yyyy-MM-dd) ---
    val allMoods: Flow<List<MoodLogEntity>> = db.moodLogDao().observeAll()
    fun latestMoodToday(): Flow<MoodLogEntity?> = db.moodLogDao().observeLatestForDate(todayIsoDate())

    /**
     * Inserts a new mood for [mood.logDate] or updates the existing row if one already exists.
     * Returns true if an existing row was updated, false if newly inserted.
     */
    suspend fun upsertMoodForDate(mood: MoodLogEntity): Boolean = db.withTransaction {
        val existing = db.moodLogDao().getForDate(mood.logDate)
        if (existing != null) {
            db.moodLogDao().update(
                existing.copy(
                    moodLevel = mood.moodLevel,
                    moodLabel = mood.moodLabel,
                    tags = mood.tags.ifBlank { existing.tags },
                    note = mood.note.ifBlank { existing.note },
                    recordedAt = System.currentTimeMillis()
                )
            )
            true
        } else {
            db.moodLogDao().insert(mood.copy(recordedAt = System.currentTimeMillis()))
            false
        }
    }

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
    suspend fun getScheduleById(id: Long): ScheduleEntity? = db.scheduleDao().getById(id)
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
    suspend fun updateHabitAlarm(
        habitId: Long,
        reminderTime: String?,
        alarmEnabled: Boolean,
        alarmRepeatDays: String,
        alarmSoundEnabled: Boolean,
        alarmVibrateEnabled: Boolean
    ): HabitEntity? = db.withTransaction {
        db.habitDao().updateAlarmSettings(
            habitId = habitId,
            reminderTime = reminderTime,
            alarmEnabled = alarmEnabled,
            alarmRepeatDays = alarmRepeatDays,
            alarmSoundEnabled = alarmSoundEnabled,
            alarmVibrateEnabled = alarmVibrateEnabled
        )
        db.habitDao().getHabitById(habitId)
    }

    suspend fun deleteHabit(id: Long) = db.habitDao().deleteHabitById(id)

    private suspend fun recalculateHabitStreakLocked(habitId: Long) {
        val logs = db.habitDao().getProtectedLogsForHabit(habitId)
        val completed = logs.filter { it.completed }.map { it.logDate }.toSet()
        val frozen = logs.filter { it.isFrozen && !it.completed }.map { it.logDate }.toSet()
        val streak = HabitStreakCalculator.compute(completed, frozen, todayIsoDate())
        db.habitDao().updateStreaks(habitId, streak.currentStreak, streak.bestStreak)
    }

    suspend fun updateHabitTarget(
        habitId: Long,
        name: String,
        description: String,
        targetPeriod: String,
        targetCount: Int
    ): HabitEntity? = db.withTransaction {
        val existing = db.habitDao().getHabitById(habitId) ?: return@withTransaction null
        val safeCount = targetCount.coerceAtLeast(1)
        val safePeriod = targetPeriod.uppercase().takeIf { it in setOf("DAILY", "WEEKLY", "MONTHLY") } ?: "DAILY"
        val updated = existing.copy(
            name = name.trim(),
            description = description.trim(),
            targetPeriod = safePeriod,
            targetCount = safeCount,
            targetPerWeek = if (safePeriod == "WEEKLY") safeCount.coerceIn(1, 7) else existing.targetPerWeek
        )
        db.habitDao().updateHabit(updated)
        updated
    }

    suspend fun incrementHabitProgress(habitId: Long, isoDate: String = todayIsoDate()): Pair<Int, Boolean> =
        db.withTransaction {
            val habit = db.habitDao().getHabitById(habitId) ?: return@withTransaction (0 to false)
            val existing = db.habitDao().getLogForDate(habitId, isoDate)
            val dailyGoal = if (habit.targetPeriod == "DAILY") habit.targetCount.coerceAtLeast(1) else 1

            val currentProgress = when {
                existing == null -> 0
                existing.progressCount > 0 -> existing.progressCount
                existing.completed -> 1
                else -> 0
            }
            val nextProgress = currentProgress + 1
            val reachedCompleted = if (habit.targetPeriod == "DAILY") {
                nextProgress >= dailyGoal
            } else {
                true
            }

            if (existing != null && existing.isFrozen && !existing.completed) {
                db.habitDao().updateFreezeTokens(
                    habitId = habitId,
                    freezeCount = (habit.freezeCount + 1).coerceAtMost(5),
                    freezeUsedCount = (habit.freezeUsedCount - 1).coerceAtLeast(0)
                )
            }

            db.habitDao().insertLog(
                HabitLogEntity(
                    id = existing?.id ?: 0L,
                    habitId = habitId,
                    logDate = isoDate,
                    completed = reachedCompleted,
                    isFrozen = false,
                    progressCount = nextProgress,
                    completedAt = System.currentTimeMillis()
                )
            )
            recalculateHabitStreakLocked(habitId)
            nextProgress to reachedCompleted
        }

    suspend fun toggleHabitForDate(habitId: Long, isoDate: String = todayIsoDate()) {
        db.withTransaction {
            val habit = db.habitDao().getHabitById(habitId)
            val existing = db.habitDao().getLogForDate(habitId, isoDate)
            val fullCount = if (habit?.targetPeriod == "DAILY") (habit.targetCount.coerceAtLeast(1)) else 1
            when {
                existing == null -> {
                    db.habitDao().insertLog(
                        HabitLogEntity(
                            habitId = habitId,
                            logDate = isoDate,
                            completed = true,
                            isFrozen = false,
                            progressCount = fullCount
                        )
                    )
                }
                existing.completed -> {
                    db.habitDao().deleteLog(habitId, isoDate)
                }
                existing.isFrozen -> {
                    // Switching from frozen to completed refunds the freeze token
                    db.habitDao().insertLog(
                        existing.copy(
                            completed = true,
                            isFrozen = false,
                            progressCount = maxOf(existing.progressCount, fullCount)
                        )
                    )
                    if (habit != null) {
                        db.habitDao().updateFreezeTokens(
                            habitId = habitId,
                            freezeCount = (habit.freezeCount + 1).coerceAtMost(5),
                            freezeUsedCount = (habit.freezeUsedCount - 1).coerceAtLeast(0)
                        )
                    }
                }
                else -> {
                    db.habitDao().insertLog(
                        existing.copy(
                            completed = true,
                            progressCount = maxOf(existing.progressCount, fullCount),
                            completedAt = System.currentTimeMillis()
                        )
                    )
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

    /**
     * Marks/clears a calendar date as Libur / Sakit / Cuti across all active habits
     * so streaks are preserved without consuming limited freeze tokens.
     */
    suspend fun setDateVacationFreezeForAllHabits(isoDate: String, reason: String) {
        db.withTransaction {
            val habits = db.habitDao().getAllHabitsOnce().filter { !it.isArchived }
            val normalizedReason = reason.trim().uppercase()
            habits.forEach { habit ->
                val existing = db.habitDao().getLogForDate(habit.id, isoDate)
                if (normalizedReason.isBlank()) {
                    if (existing != null && existing.isFrozen && !existing.completed && existing.freezeReason.isNotBlank()) {
                        db.habitDao().deleteLog(habit.id, isoDate)
                        recalculateHabitStreakLocked(habit.id)
                    }
                } else {
                    if (existing == null) {
                        db.habitDao().insertLog(
                            HabitLogEntity(
                                habitId = habit.id,
                                logDate = isoDate,
                                completed = false,
                                isFrozen = true,
                                freezeReason = normalizedReason
                            )
                        )
                        recalculateHabitStreakLocked(habit.id)
                    } else if (!existing.completed) {
                        db.habitDao().insertLog(
                            existing.copy(
                                isFrozen = true,
                                freezeReason = normalizedReason
                            )
                        )
                        recalculateHabitStreakLocked(habit.id)
                    }
                }
            }
        }
    }

    // --- Jurnal ---
    val allJournalEntries: Flow<List<JournalEntryEntity>> = db.journalDao().observeAll()
    fun observeJournalByDate(isoDate: String): Flow<JournalEntryEntity?> = db.journalDao().observeByDate(isoDate)
    suspend fun saveJournalEntry(entry: JournalEntryEntity): Long =
        db.journalDao().upsert(entry.copy(updatedAt = System.currentTimeMillis()))
    suspend fun importJournalEntries(entries: List<JournalEntryEntity>) {
        if (entries.isEmpty()) return
        db.journalDao().insertAll(entries.map { it.copy(updatedAt = System.currentTimeMillis()) })
    }
    suspend fun deleteJournalEntry(id: Long) = db.journalDao().deleteById(id)

    // --- Catatan Cepat Pelanggan ---
    val allCustomerNotes: Flow<List<CustomerNoteEntity>> = db.customerNoteDao().observeAll()
    suspend fun saveCustomerNote(displayName: String, phoneNumber: String, note: String) {
        val cleanPhone = sanitizeIndonesianPhone(phoneNumber)
        val key = if (cleanPhone.isNotBlank()) "ph:$cleanPhone" else "nm:${displayName.trim().lowercase()}"
        if (key == "nm:") return
        val existing = db.customerNoteDao().getByKey(key)
        if (note.trim().isEmpty()) {
            existing?.let { db.customerNoteDao().deleteById(it.id) }
            return
        }
        db.customerNoteDao().upsert(
            CustomerNoteEntity(
                id = existing?.id ?: 0L,
                customerKey = key,
                displayName = displayName.trim(),
                phoneNumber = cleanPhone,
                note = note.trim(),
                updatedAt = System.currentTimeMillis()
            )
        )
    }
    suspend fun deleteCustomerNote(id: Long) = db.customerNoteDao().deleteById(id)

    // --- Target Tabungan ---
    val allSavingGoals: Flow<List<SavingGoalEntity>> = db.savingGoalDao().observeAll()
    suspend fun saveSavingGoal(goal: SavingGoalEntity): Long =
        if (goal.id == 0L) db.savingGoalDao().insert(goal)
        else {
            db.savingGoalDao().update(goal.copy(updatedAt = System.currentTimeMillis()))
            goal.id
        }
    suspend fun deleteSavingGoal(id: Long) = db.savingGoalDao().deleteById(id)

    // --- Anggaran per Kategori ---
    val allCategoryBudgets: Flow<List<CategoryBudgetEntity>> = db.categoryBudgetDao().observeAll()
    suspend fun saveCategoryBudget(categoryId: Long, monthKey: String, limitAmount: Long) {
        db.categoryBudgetDao().upsert(
            CategoryBudgetEntity(
                categoryId = categoryId,
                monthKey = monthKey,
                limitAmount = limitAmount.coerceAtLeast(0L),
                updatedAt = System.currentTimeMillis()
            )
        )
    }
    suspend fun deleteCategoryBudget(id: Long) = db.categoryBudgetDao().deleteById(id)

    // --- Tagihan Rutin (Recurring) ---
    val allRecurringBills: Flow<List<RecurringBillEntity>> = db.recurringBillDao().observeAll()
    suspend fun saveRecurringBill(bill: RecurringBillEntity): Long =
        if (bill.id == 0L) db.recurringBillDao().insert(bill)
        else {
            db.recurringBillDao().update(bill)
            bill.id
        }
    suspend fun markRecurringBillPaid(id: Long, monthKey: String) =
        db.recurringBillDao().markPaidForMonth(id, monthKey)
    suspend fun deleteRecurringBill(id: Long) = db.recurringBillDao().deleteById(id)

    // --- Phase 7: Pulsa Cost History & Notification Drafts ---
    val allPulsaCostHistory: Flow<List<PulsaCostHistoryEntity>> = db.pulsaCostHistoryDao().observeAll()
    val pendingNotificationDrafts: Flow<List<NotificationTxDraftEntity>> = db.notificationTxDraftDao().observePending()
    suspend fun updateDraftStatus(id: Long, status: String) = db.notificationTxDraftDao().updateStatus(id, status)

    // --- Quick Starter Templates (non-duplicating) ---
    suspend fun loadQuickStarterTemplates(): Pair<Int, Int> = db.withTransaction {
        val existingCats = db.categoryDao().getAllCategoriesOnce()
            .filter { !it.isArchived }
            .map { "${it.kind.name}:${it.name.trim().lowercase()}" }
            .toSet()

        val starterCategories = listOf(
            CategoryEntity(name = "Makan", kind = com.example.core.model.CategoryKind.PENGELUARAN, iconName = "food", colorHex = "#B34B3E", isDefault = true),
            CategoryEntity(name = "Transport", kind = com.example.core.model.CategoryKind.PENGELUARAN, iconName = "car", colorHex = "#3B6D8C", isDefault = true),
            CategoryEntity(name = "Tagihan", kind = com.example.core.model.CategoryKind.PENGELUARAN, iconName = "bolt", colorHex = "#6C6382", isDefault = true),
            CategoryEntity(name = "Hiburan", kind = com.example.core.model.CategoryKind.PENGELUARAN, iconName = "gift", colorHex = "#9B7438", isDefault = true),
            CategoryEntity(name = "Gaji", kind = com.example.core.model.CategoryKind.PEMASUKAN, iconName = "salary", colorHex = "#3D6B57", isDefault = true)
        ).filter { "${it.kind.name}:${it.name.trim().lowercase()}" !in existingCats }

        if (starterCategories.isNotEmpty()) {
            db.categoryDao().insertAll(starterCategories)
        }

        val existingHabits = db.habitDao().getAllHabitsOnce()
            .filter { !it.isArchived }
            .map { it.name.trim().lowercase() }
            .toSet()

        val starterHabits = listOf(
            HabitEntity(
                name = "Minum air",
                description = "Minimal 8 gelas / 2 liter per hari",
                iconName = "water",
                colorHex = "#3B6D8C",
                targetPerWeek = 7
            ),
            HabitEntity(
                name = "Olahraga",
                description = "Gerak badan ringan 20–30 menit",
                iconName = "fitness",
                colorHex = "#3D6B57",
                targetPerWeek = 4
            ),
            HabitEntity(
                name = "Tidur cukup",
                description = "Istirahat 7–8 jam setiap malam",
                iconName = "calm",
                colorHex = "#6C6382",
                targetPerWeek = 7
            )
        ).filter { it.name.trim().lowercase() !in existingHabits }

        if (starterHabits.isNotEmpty()) {
            db.habitDao().insertHabits(starterHabits)
        }

        starterCategories.size to starterHabits.size
    }

    // --- Fresh Start (wipe all Room data atomically) ---
    suspend fun wipeAllUserData() {
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            db.clearAllTables()
        }
    }
}
