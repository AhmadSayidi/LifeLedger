package com.example.domain.repository

import androidx.room.withTransaction
import com.example.core.model.DebtDirection
import com.example.core.model.DebtStatus
import com.example.core.model.PulsaSource
import com.example.core.model.TransactionType
import com.example.core.util.sanitizeIndonesianPhone
import com.example.core.util.shiftIsoDate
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
import com.example.data.local.entity.TransferPresetEntity
import com.example.data.local.entity.GamificationEventEntity
import com.example.data.local.entity.GamificationProfileEntity
import com.example.data.local.entity.buildPulsaProductKey
import com.example.core.model.TransferLabel
import com.example.domain.usecase.GamificationEngine
import com.example.domain.usecase.HabitStreakCalculator
import kotlinx.coroutines.flow.Flow
import kotlin.random.Random

data class DailyChestResult(
    val comboXp: Int,
    val coins: Int,
    val gotFreeFreeze: Boolean,
    val chestProgress: Int,
    val alreadyOpened: Boolean = false
)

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
    suspend fun saveTransaction(tx: TransactionEntity): Long = db.withTransaction {
        val isNew = tx.id == 0L
        val savedId = if (isNew) db.transactionDao().insert(tx)
        else {
            db.transactionDao().update(tx)
            tx.id
        }
        if (isNew) {
            awardGamificationLocked(
                eventType = GamificationEngine.EVENT_TX_CREATE,
                xp = 10,
                coins = 5,
                maxPerDay = GamificationEngine.MAX_TX_REWARDS_PER_DAY
            )
        }
        savedId
    }
    suspend fun deleteTransaction(id: Long) = db.transactionDao().deleteById(id)

    // --- Bisnis Pulsa ---
    val allPulsaTransactions: Flow<List<PulsaTransactionEntity>> = db.pulsaTransactionDao().observeAll()
    suspend fun getAllPulsaExternalIds(): Set<String> =
        db.pulsaTransactionDao().getAllExternalIds().toSet()

    suspend fun savePulsaTransaction(item: PulsaTransactionEntity): Long = db.withTransaction {
        recordPulsaCostChangeLocked(item, source = "MANUAL")
        val savedId = if (item.id == 0L) db.pulsaTransactionDao().insert(item)
        else {
            db.pulsaTransactionDao().update(item)
            item.id
        }
        val persisted = item.copy(id = savedId)
        val synced = syncPulsaAccountingLocked(persisted, hadPriorModalTx = persisted.modalTransactionId != null)
        db.pulsaTransactionDao().update(synced)
        if (item.id == 0L && synced.status.equals("Sukses", ignoreCase = true)) {
            awardGamificationLocked(
                eventType = GamificationEngine.EVENT_PULSA_SALE,
                xp = 15,
                coins = 10,
                maxPerDay = GamificationEngine.MAX_PULSA_REWARDS_PER_DAY
            )
        }
        savedId
    }

    suspend fun importPulsaBatch(items: List<PulsaTransactionEntity>): Int = db.withTransaction {
        if (items.isEmpty()) return@withTransaction 0
        items.forEach { recordPulsaCostChangeLocked(it, source = "EXCEL") }
        db.pulsaTransactionDao().insertAllIgnoreDuplicates(items).count { it != -1L }
    }

    private suspend fun syncPulsaAccountingLocked(
        item: PulsaTransactionEntity,
        hadPriorModalTx: Boolean
    ): PulsaTransactionEntity {
        val isSuccess = item.status.equals("Sukses", ignoreCase = true)
        val isFailed = item.status.equals("Gagal", ignoreCase = true)
        val isKasbon = item.paymentStatus.equals("KASBON", ignoreCase = true)
        val modalAmount = (item.costPrice ?: item.price).coerceAtLeast(0L)
        val modalAccId = item.accountId

        var modalTxId = item.modalTransactionId
        var incomeTxId = item.incomeTransactionId
        var linkedDebtId = item.linkedDebtId
        var isRefunded = item.isRefunded
        var refundTxId = item.refundTransactionId

        // 1. Sync modal deduction from Business account when Sukses
        if (isSuccess && modalAccId != null && modalAmount > 0L) {
            // If previously refunded via legacy refund tx, clean it up before deducting modal again
            if (refundTxId != null) {
                db.transactionDao().deleteById(refundTxId)
                refundTxId = null
                isRefunded = false
            }
            val existingModal = modalTxId?.let { db.transactionDao().getById(it) }
            if (existingModal != null) {
                db.transactionDao().update(
                    existingModal.copy(
                        amount = modalAmount,
                        accountId = modalAccId,
                        title = "Modal Pulsa (${item.product})",
                        note = "Auto-potong modal ID: ${item.externalId}",
                        occurredAt = item.transactionDate
                    )
                )
            } else {
                modalTxId = db.transactionDao().insert(
                    TransactionEntity(
                        type = TransactionType.PENGELUARAN,
                        amount = modalAmount,
                        accountId = modalAccId,
                        title = "Modal Pulsa (${item.product})",
                        note = "Auto-potong modal ID: ${item.externalId}",
                        occurredAt = item.transactionDate
                    )
                )
            }
        } else {
            // Pending or Gagal: remove linked modal deduction so balance is automatically refunded
            if (modalTxId != null) {
                db.transactionDao().deleteById(modalTxId)
                modalTxId = null
                if (isFailed) {
                    isRefunded = true
                }
            } else if (isFailed && !hadPriorModalTx && item.source == PulsaSource.EXCEL_IMPORT && !isRefunded && modalAccId != null && modalAmount > 0L) {
                // Legacy Excel-imported row that didn't have modalTransactionId: use refund tx
                refundTxId = db.transactionDao().insert(
                    TransactionEntity(
                        type = TransactionType.PEMASUKAN,
                        amount = modalAmount,
                        accountId = modalAccId,
                        title = "Refund Modal Pulsa (${item.product})",
                        note = "Auto-refund transaksi Gagal ID: ${item.externalId}",
                        occurredAt = System.currentTimeMillis()
                    )
                )
                isRefunded = true
            }
        }

        // 2. Sync Lunas income OR Kasbon Piutang
        if (isSuccess && !isKasbon) {
            // If switched from Kasbon -> Lunas and linked debt has zero payments, remove the unpaid debt
            if (linkedDebtId != null) {
                val existingDebt = db.debtDao().getById(linkedDebtId)
                if (existingDebt != null && existingDebt.paidAmount == 0L) {
                    db.debtDao().deleteById(existingDebt.id)
                    linkedDebtId = null
                }
            }
            val recvAccId = item.receiveAccountId
            if (recvAccId != null && item.price > 0L && !item.isPricePending) {
                val existingIncome = incomeTxId?.let { db.transactionDao().getById(it) }
                if (existingIncome != null) {
                    db.transactionDao().update(
                        existingIncome.copy(
                            amount = item.price,
                            accountId = recvAccId,
                            title = "Penjualan Pulsa (${item.product})",
                            note = "Auto-masuk lunas ID: ${item.externalId}",
                            occurredAt = item.transactionDate
                        )
                    )
                } else {
                    incomeTxId = db.transactionDao().insert(
                        TransactionEntity(
                            type = TransactionType.PEMASUKAN,
                            amount = item.price,
                            accountId = recvAccId,
                            title = "Penjualan Pulsa (${item.product})",
                            note = "Auto-masuk lunas ID: ${item.externalId}",
                            occurredAt = item.transactionDate
                        )
                    )
                }
            } else if (recvAccId == null && incomeTxId != null) {
                db.transactionDao().deleteById(incomeTxId)
                incomeTxId = null
            }
        } else if (isSuccess && isKasbon) {
            // Kasbon: remove direct sale income if any, and ensure a linked PIUTANG exists
            if (incomeTxId != null) {
                db.transactionDao().deleteById(incomeTxId)
                incomeTxId = null
            }
            val buyerLabel = item.buyerName.trim()
                .ifBlank { item.customerId.trim() }
                .ifBlank { item.phoneNumber.trim() }
                .ifBlank { "Pembeli ${item.product}" }
            val cleanPhone = sanitizeIndonesianPhone(item.phoneNumber)
            val existingDebt = linkedDebtId?.let { db.debtDao().getById(it) }
            if (existingDebt != null) {
                val safePrincipal = item.price.coerceAtLeast(1L)
                val safePaid = existingDebt.paidAmount.coerceAtMost(safePrincipal)
                val newDebtStatus = when {
                    safePaid >= safePrincipal -> DebtStatus.LUNAS
                    safePaid > 0L -> DebtStatus.SEBAGIAN
                    else -> DebtStatus.BELUM_LUNAS
                }
                db.debtDao().update(
                    existingDebt.copy(
                        personName = buyerLabel,
                        principalAmount = safePrincipal,
                        paidAmount = safePaid,
                        status = newDebtStatus,
                        phoneNumber = cleanPhone.ifBlank { existingDebt.phoneNumber },
                        note = "Kasbon Pulsa: ${item.product} (${item.externalId})",
                        linkedPulsaId = item.id,
                        updatedAt = System.currentTimeMillis()
                    )
                )
            } else if (item.price > 0L) {
                linkedDebtId = db.debtDao().insert(
                    DebtEntity(
                        direction = DebtDirection.PIUTANG,
                        personName = buyerLabel,
                        principalAmount = item.price,
                        paidAmount = 0L,
                        status = DebtStatus.BELUM_LUNAS,
                        accountId = null,
                        phoneNumber = cleanPhone,
                        note = "Kasbon Pulsa: ${item.product} (${item.externalId})",
                        linkedPulsaId = item.id
                    )
                )
            }
        } else {
            // Pending or Gagal: clean up income and unpaid kasbon debt
            if (incomeTxId != null) {
                db.transactionDao().deleteById(incomeTxId)
                incomeTxId = null
            }
            if (linkedDebtId != null) {
                val existingDebt = db.debtDao().getById(linkedDebtId)
                if (existingDebt != null && existingDebt.paidAmount == 0L) {
                    db.debtDao().deleteById(existingDebt.id)
                    linkedDebtId = null
                }
            }
        }

        return item.copy(
            modalTransactionId = modalTxId,
            incomeTransactionId = incomeTxId,
            linkedDebtId = linkedDebtId,
            isRefunded = isRefunded,
            refundTransactionId = refundTxId
        )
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
     * Automatically syncs modal deduction/refund and income/kasbon links.
     */
    suspend fun changePulsaStatus(
        pulsaId: Long,
        newStatus: String,
        refundAccountId: Long?
    ): String = db.withTransaction {
        val current = db.pulsaTransactionDao().getById(pulsaId) ?: return@withTransaction "Transaksi tidak ditemukan."
        val targetNorm = newStatus.trim()
        val hadModalTx = current.modalTransactionId != null
        val candidate = current.copy(
            status = targetNorm,
            accountId = refundAccountId ?: current.accountId
        )
        val synced = syncPulsaAccountingLocked(candidate, hadPriorModalTx = hadModalTx)
        db.pulsaTransactionDao().update(synced)
        if (!current.status.equals("Sukses", ignoreCase = true) && targetNorm.equals("Sukses", ignoreCase = true)) {
            awardGamificationLocked(
                eventType = GamificationEngine.EVENT_PULSA_SALE,
                xp = 15,
                coins = 10,
                maxPerDay = GamificationEngine.MAX_PULSA_REWARDS_PER_DAY
            )
        }
        when {
            targetNorm.equals("Gagal", ignoreCase = true) && (hadModalTx || synced.refundTransactionId != null) ->
                "Status Gagal — modal otomatis dikembalikan ke rekening Bisnis."
            targetNorm.equals("Sukses", ignoreCase = true) && synced.modalTransactionId != null ->
                "Status Sukses — saldo rekening Bisnis & pembayaran tersinkron."
            else -> "Status diubah ke $targetNorm."
        }
    }

    /**
     * Full edit of a Pulsa transaction. Keeps linked modal, income, refund, and kasbon debt accurate.
     */
    suspend fun updatePulsaDetail(
        updated: PulsaTransactionEntity,
        refundAccountId: Long? = updated.accountId
    ): String = db.withTransaction {
        val current = db.pulsaTransactionDao().getById(updated.id)
            ?: return@withTransaction "Transaksi pulsa tidak ditemukan."

        val hadModalTx = current.modalTransactionId != null
        val targetAcc = refundAccountId ?: updated.accountId ?: current.accountId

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

        val candidate = updated.copy(
            accountId = targetAcc,
            isPricePending = false,
            modalTransactionId = current.modalTransactionId,
            incomeTransactionId = current.incomeTransactionId,
            linkedDebtId = current.linkedDebtId,
            refundTransactionId = current.refundTransactionId,
            isRefunded = current.isRefunded
        )
        val synced = syncPulsaAccountingLocked(candidate, hadPriorModalTx = hadModalTx)
        db.pulsaTransactionDao().update(synced)
        "Transaksi pulsa & saldo tersinkron."
    }

    suspend fun deletePulsaTransaction(id: Long) = db.withTransaction {
        val existing = db.pulsaTransactionDao().getById(id) ?: return@withTransaction
        if (existing.modalTransactionId != null) {
            db.transactionDao().deleteById(existing.modalTransactionId)
        }
        if (existing.refundTransactionId != null) {
            db.transactionDao().deleteById(existing.refundTransactionId)
        }
        if (existing.linkedDebtId == null && existing.incomeTransactionId != null) {
            db.transactionDao().deleteById(existing.incomeTransactionId)
        } else if (existing.linkedDebtId != null) {
            val debt = db.debtDao().getById(existing.linkedDebtId)
            if (debt != null && debt.paidAmount == 0L) {
                db.debtDao().deleteById(debt.id)
            }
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

        // When a Kasbon Piutang linked to a Pulsa transaction reaches LUNAS,
        // update the Pulsa payment status to LUNAS without double-counting income.
        if (debt.direction == DebtDirection.PIUTANG && debt.linkedPulsaId != null && newStatus == DebtStatus.LUNAS) {
            val linkedPulsa = db.pulsaTransactionDao().getById(debt.linkedPulsaId)
            if (linkedPulsa != null) {
                db.pulsaTransactionDao().update(
                    linkedPulsa.copy(
                        paymentStatus = "LUNAS",
                        receiveAccountId = accountId ?: linkedPulsa.receiveAccountId,
                        incomeTransactionId = linkedTxId ?: linkedPulsa.incomeTransactionId
                    )
                )
            }
        }

        if (debt.status != DebtStatus.LUNAS && newStatus == DebtStatus.LUNAS) {
            awardGamificationLocked(
                eventType = GamificationEngine.EVENT_DEBT_PAID,
                xp = 15,
                coins = 10,
                maxPerDay = GamificationEngine.MAX_DEBT_REWARDS_PER_DAY
            )
        }
    }

    suspend fun createSplitBillPiutangIfAbsent(
        billId: String,
        participantUid: String,
        personName: String,
        amount: Long,
        note: String
    ): Long = db.withTransaction {
        if (billId.isBlank() || participantUid.isBlank() || amount <= 0L) return@withTransaction 0L
        val existing = db.debtDao().getBySplitBillAndParticipant(billId, participantUid)
        if (existing != null) return@withTransaction existing.id
        db.debtDao().insert(
            DebtEntity(
                direction = DebtDirection.PIUTANG,
                personName = personName.trim().ifBlank { "Teman" },
                principalAmount = amount,
                paidAmount = 0L,
                status = DebtStatus.BELUM_LUNAS,
                note = note.trim(),
                linkedSplitBillId = billId,
                linkedSplitParticipantUid = participantUid
            )
        )
    }

    suspend fun markSplitBillPiutangPaid(
        billId: String,
        participantUid: String,
        personName: String,
        fallbackAmount: Long,
        receiveAccountId: Long?,
        note: String
    ): Boolean {
        val debt = db.debtDao().getBySplitBillAndParticipant(billId, participantUid) ?: run {
            val newId = createSplitBillPiutangIfAbsent(billId, participantUid, personName, fallbackAmount, note)
            if (newId <= 0L) return false
            db.debtDao().getById(newId) ?: return false
        }
        val remaining = (debt.principalAmount - debt.paidAmount).coerceAtLeast(0L)
        if (remaining <= 0L || debt.status == DebtStatus.LUNAS) return false
        recordDebtPayment(
            debt = debt,
            paymentAmount = remaining,
            accountId = receiveAccountId,
            note = note
        )
        return true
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

    // --- Mood (Check-in tiap slot 4 jam dalam sehari) ---
    val allMoods: Flow<List<MoodLogEntity>> = db.moodLogDao().observeAll()
    fun latestMoodToday(): Flow<MoodLogEntity?> = db.moodLogDao().observeLatestForDate(todayIsoDate())

    /**
     * Inserts a new mood for [mood.logDate] in the current 4-hour slot, or updates the existing
     * entry in that same 4-hour slot. Returns true if an existing slot entry was updated.
     */
    suspend fun upsertMoodForDate(mood: MoodLogEntity): Boolean = db.withTransaction {
        val now = System.currentTimeMillis()
        val currentSlot = com.example.ui.activity.MoodVisualPalette.slotIndexForTime(now)
        val sameDayEntries = db.moodLogDao().getAllForDate(mood.logDate)
        val existingInSlot = sameDayEntries.lastOrNull {
            com.example.ui.activity.MoodVisualPalette.slotIndexForTime(it.recordedAt) == currentSlot
        }
        if (existingInSlot != null) {
            db.moodLogDao().update(
                existingInSlot.copy(
                    moodLevel = mood.moodLevel,
                    moodLabel = mood.moodLabel,
                    tags = mood.tags.ifBlank { existingInSlot.tags },
                    note = mood.note.ifBlank { existingInSlot.note },
                    recordedAt = now
                )
            )
            true
        } else {
            db.moodLogDao().insert(mood.copy(recordedAt = now))
            // Award daily Journal + Mood reward once per day
            if (sameDayEntries.isEmpty()) {
                val hasJournalToday = db.journalDao().getAllOnce().any { it.entryDate == mood.logDate }
                if (hasJournalToday) {
                    awardGamificationLocked(
                        eventType = GamificationEngine.EVENT_JOURNAL_MOOD,
                        xp = 20,
                        coins = 10,
                        maxPerDay = 1
                    )
                }
            }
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
            val today = todayIsoDate()
            if (isoDate != today) {
                return@withTransaction (0 to false)
            }
            val habit = db.habitDao().getHabitById(habitId) ?: return@withTransaction (0 to false)
            val existing = db.habitDao().getLogForDate(habitId, isoDate)
            val period = habit.targetPeriod.uppercase()
            val targetCount = habit.targetCount.coerceAtLeast(1)

            val currentDayProgress = when {
                existing == null -> 0
                existing.progressCount > 0 -> existing.progressCount
                existing.completed -> 1
                else -> 0
            }

            if (period == "DAILY") {
                if (currentDayProgress >= targetCount) {
                    return@withTransaction (targetCount to true)
                }
            } else {
                val allHabitLogs = db.habitDao().getProtectedLogsForHabit(habitId)
                val periodTotal = when (period) {
                    "WEEKLY" -> {
                        val cal = java.util.Calendar.getInstance()
                        val dow = cal.get(java.util.Calendar.DAY_OF_WEEK)
                        val offsetFromMonday = if (dow == java.util.Calendar.SUNDAY) 6 else dow - java.util.Calendar.MONDAY
                        val weekDates = (0..6).map { com.example.core.util.shiftIsoDate(today, it - offsetFromMonday) }.toSet()
                        allHabitLogs.filter { it.logDate in weekDates }.sumOf { log ->
                            if (log.progressCount > 0) log.progressCount else if (log.completed) 1 else 0
                        }
                    }
                    "MONTHLY" -> {
                        val monthPrefix = today.take(7)
                        allHabitLogs.filter { it.logDate.startsWith(monthPrefix) }.sumOf { log ->
                            if (log.progressCount > 0) log.progressCount else if (log.completed) 1 else 0
                        }
                    }
                    else -> currentDayProgress
                }
                if (periodTotal >= targetCount) {
                    return@withTransaction (currentDayProgress to true)
                }
            }

            val nextProgress = if (period == "DAILY") {
                (currentDayProgress + 1).coerceAtMost(targetCount)
            } else {
                currentDayProgress + 1
            }
            val reachedCompleted = if (period == "DAILY") {
                nextProgress >= targetCount
            } else {
                true
            }

            if (existing != null && existing.isFrozen && !existing.completed && existing.freezeReason.isBlank()) {
                val profile = db.gamificationDao().getProfileOnce() ?: GamificationProfileEntity()
                db.gamificationDao().upsertProfile(
                    profile.copy(
                        streakFreezes = (profile.streakFreezes + 1).coerceAtMost(GamificationEngine.MAX_STREAK_FREEZES),
                        updatedAt = System.currentTimeMillis()
                    )
                )
            }

            db.habitDao().insertLog(
                HabitLogEntity(
                    id = existing?.id ?: 0L,
                    habitId = habitId,
                    logDate = isoDate,
                    completed = reachedCompleted,
                    isFrozen = false,
                    freezeReason = "",
                    progressCount = nextProgress,
                    completedAt = System.currentTimeMillis()
                )
            )
            recalculateHabitStreakLocked(habitId)
            val becameCompleted = (existing?.completed != true) && reachedCompleted
            if (becameCompleted && isoDate == today) {
                awardGamificationLocked(
                    eventType = GamificationEngine.EVENT_HABIT_DONE,
                    xp = 15,
                    coins = 5,
                    maxPerDay = GamificationEngine.MAX_HABIT_REWARDS_PER_DAY
                )
            }
            nextProgress to reachedCompleted
        }

    suspend fun toggleHabitForDate(habitId: Long, isoDate: String = todayIsoDate()): Boolean {
        val today = todayIsoDate()
        if (isoDate != today) return false
        return db.withTransaction {
            val habit = db.habitDao().getHabitById(habitId)
            val existing = db.habitDao().getLogForDate(habitId, isoDate)
            val fullCount = if (habit?.targetPeriod == "DAILY") (habit.targetCount.coerceAtLeast(1)) else 1
            val completedNow = when {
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
                    true
                }
                existing.completed -> {
                    db.habitDao().deleteLog(habitId, isoDate)
                    false
                }
                existing.isFrozen -> {
                    // Switching from frozen to completed refunds token only if it was a token Freeze (not Libur/Sakit/Cuti)
                    db.habitDao().insertLog(
                        existing.copy(
                            completed = true,
                            isFrozen = false,
                            freezeReason = "",
                            progressCount = maxOf(existing.progressCount, fullCount).coerceAtMost(fullCount)
                        )
                    )
                    if (existing.freezeReason.isBlank()) {
                        val profile = db.gamificationDao().getProfileOnce() ?: GamificationProfileEntity()
                        db.gamificationDao().upsertProfile(
                            profile.copy(
                                streakFreezes = (profile.streakFreezes + 1).coerceAtMost(GamificationEngine.MAX_STREAK_FREEZES),
                                updatedAt = System.currentTimeMillis()
                            )
                        )
                    }
                    true
                }
                else -> {
                    db.habitDao().insertLog(
                        existing.copy(
                            completed = true,
                            progressCount = maxOf(existing.progressCount, fullCount).coerceAtMost(fullCount),
                            completedAt = System.currentTimeMillis()
                        )
                    )
                    true
                }
            }
            recalculateHabitStreakLocked(habitId)
            if (completedNow && isoDate == today) {
                awardGamificationLocked(
                    eventType = GamificationEngine.EVENT_HABIT_DONE,
                    xp = 15,
                    coins = 5,
                    maxPerDay = GamificationEngine.MAX_HABIT_REWARDS_PER_DAY
                )
            }
            true
        }
    }

    suspend fun toggleFreezeForDate(habitId: Long, isoDate: String): Boolean {
        val today = todayIsoDate()
        if (isoDate != today) return false
        return db.withTransaction {
            db.habitDao().getHabitById(habitId) ?: return@withTransaction false
            val existing = db.habitDao().getLogForDate(habitId, isoDate)
            val profile = db.gamificationDao().getProfileOnce() ?: GamificationProfileEntity()
            when {
                existing != null && existing.isFrozen -> {
                    db.habitDao().deleteLog(habitId, isoDate)
                    if (existing.freezeReason.isBlank()) {
                        db.gamificationDao().upsertProfile(
                            profile.copy(
                                streakFreezes = (profile.streakFreezes + 1).coerceAtMost(GamificationEngine.MAX_STREAK_FREEZES),
                                updatedAt = System.currentTimeMillis()
                            )
                        )
                    }
                    recalculateHabitStreakLocked(habitId)
                    true
                }
                existing != null && existing.completed -> {
                    false // Completed day does not need a freeze
                }
                profile.streakFreezes <= 0 -> {
                    false
                }
                else -> {
                    db.habitDao().insertLog(
                        HabitLogEntity(
                            habitId = habitId,
                            logDate = isoDate,
                            completed = false,
                            isFrozen = true,
                            freezeReason = ""
                        )
                    )
                    db.gamificationDao().upsertProfile(
                        profile.copy(
                            streakFreezes = (profile.streakFreezes - 1).coerceAtLeast(0),
                            lastFreezeUsedDate = today,
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                    recalculateHabitStreakLocked(habitId)
                    true
                }
            }
        }
    }

    /**
     * Marks/clears today's date as Libur / Sakit / Cuti across all active habits
     * with a shared monthly quota of MAX_MONTHLY_LEAVE_DAYS (4 days/month).
     */
    suspend fun setDateVacationFreezeForAllHabits(isoDate: String, reason: String): Result<String> {
        val today = todayIsoDate()
        if (isoDate != today) {
            return Result.failure(IllegalStateException("Hanya tanggal hari ini yang dapat diubah."))
        }
        return db.withTransaction {
            val habits = db.habitDao().getAllHabitsOnce().filter { !it.isArchived }
            val normalizedReason = reason.trim().uppercase()
            val allLogs = db.habitDao().getAllLogsOnce()
            val monthPrefix = isoDate.take(7)

            if (normalizedReason.isBlank()) {
                habits.forEach { habit ->
                    val existing = db.habitDao().getLogForDate(habit.id, isoDate)
                    if (existing != null && existing.isFrozen && !existing.completed && existing.freezeReason.isNotBlank()) {
                        db.habitDao().deleteLog(habit.id, isoDate)
                        recalculateHabitStreakLocked(habit.id)
                    }
                }
                val usedAfter = HabitStreakCalculator.countMonthlyLeaveDates(
                    db.habitDao().getAllLogsOnce(),
                    monthPrefix
                )
                val remaining = (HabitStreakCalculator.MAX_MONTHLY_LEAVE_DAYS - usedAfter).coerceAtLeast(0)
                return@withTransaction Result.success(
                    "Penanda libur/cuti dihapus. Sisa kuota bulan ini: $remaining/${HabitStreakCalculator.MAX_MONTHLY_LEAVE_DAYS}."
                )
            }

            val alreadyHasLeaveToday = allLogs.any {
                it.logDate == isoDate && it.isFrozen && !it.completed && it.freezeReason.isNotBlank()
            }
            val usedThisMonth = HabitStreakCalculator.countMonthlyLeaveDates(allLogs, monthPrefix)
            if (!alreadyHasLeaveToday && usedThisMonth >= HabitStreakCalculator.MAX_MONTHLY_LEAVE_DAYS) {
                return@withTransaction Result.failure(
                    IllegalStateException(
                        "Kuota Libur/Sakit/Cuti bulan ini habis (0/${HabitStreakCalculator.MAX_MONTHLY_LEAVE_DAYS}). Gunakan item Freeze untuk menjaga streak."
                    )
                )
            }

            habits.forEach { habit ->
                val existing = db.habitDao().getLogForDate(habit.id, isoDate)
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
            val usedAfter = HabitStreakCalculator.countMonthlyLeaveDates(
                db.habitDao().getAllLogsOnce(),
                monthPrefix
            )
            val remaining = (HabitStreakCalculator.MAX_MONTHLY_LEAVE_DAYS - usedAfter).coerceAtLeast(0)
            val label = normalizedReason.lowercase().replaceFirstChar { it.uppercase() }
            Result.success(
                "Hari ini ditandai $label. Sisa kuota bulan ini: $remaining/${HabitStreakCalculator.MAX_MONTHLY_LEAVE_DAYS}."
            )
        }
    }

    // --- Jurnal ---
    val allJournalEntries: Flow<List<JournalEntryEntity>> = db.journalDao().observeAll()
    fun observeJournalByDate(isoDate: String): Flow<JournalEntryEntity?> = db.journalDao().observeByDate(isoDate)
    suspend fun saveJournalEntry(entry: JournalEntryEntity): Long = db.withTransaction {
        val savedId = db.journalDao().upsert(entry.copy(updatedAt = System.currentTimeMillis()))
        if (entry.entryDate == todayIsoDate()) {
            awardGamificationLocked(
                eventType = GamificationEngine.EVENT_JOURNAL_MOOD,
                xp = 20,
                coins = 10,
                maxPerDay = 1
            )
        }
        savedId
    }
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

    // --- Preset Transfer ---
    val allTransferPresets: Flow<List<TransferPresetEntity>> = db.transferPresetDao().observeAll()

    suspend fun ensureDefaultTransferPresets() {
        if (db.transferPresetDao().count() == 0) {
            db.transferPresetDao().insert(
                TransferPresetEntity(
                    name = "Top-Up Agen Pulsa (+0.7%)",
                    transferLabel = TransferLabel.SUNTIK_MODAL,
                    fromAccountId = null,
                    toAccountId = null,
                    adminFeeType = "PERCENT",
                    adminFeeValue = 0.7,
                    sortOrder = 0
                )
            )
        }
    }

    suspend fun saveTransferPreset(preset: TransferPresetEntity): Long =
        if (preset.id == 0L) db.transferPresetDao().insert(preset)
        else {
            db.transferPresetDao().update(preset)
            preset.id
        }

    suspend fun deleteTransferPreset(id: Long) = db.transferPresetDao().deleteById(id)

    // --- Quick Starter Templates (non-duplicating) ---
    suspend fun loadQuickStarterTemplates(): Pair<Int, Int> = db.withTransaction {
        val existingCats = db.categoryDao().getAllCategoriesOnce()
            .filter { !it.isArchived }
            .map { "${it.kind.name}:${it.name.trim().lowercase()}" }
            .toSet()

        val starterCategories = listOf(
            CategoryEntity(name = "Makan", kind = com.example.core.model.CategoryKind.PENGELUARAN, iconName = "food", colorHex = "#C24F68", isDefault = true),
            CategoryEntity(name = "Transport", kind = com.example.core.model.CategoryKind.PENGELUARAN, iconName = "car", colorHex = "#8E72E3", isDefault = true),
            CategoryEntity(name = "Tagihan", kind = com.example.core.model.CategoryKind.PENGELUARAN, iconName = "bolt", colorHex = "#6E56CF", isDefault = true),
            CategoryEntity(name = "Hiburan", kind = com.example.core.model.CategoryKind.PENGELUARAN, iconName = "gift", colorHex = "#A75EB8", isDefault = true),
            CategoryEntity(name = "Gaji", kind = com.example.core.model.CategoryKind.PEMASUKAN, iconName = "salary", colorHex = "#6E56CF", isDefault = true)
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
                colorHex = "#8E72E3",
                targetPerWeek = 7
            ),
            HabitEntity(
                name = "Olahraga",
                description = "Gerak badan ringan 20–30 menit",
                iconName = "fitness",
                colorHex = "#6E56CF",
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

    /** Inserts only empty starter categories (no starter habits or sample transactions). */
    suspend fun loadEmptyStarterCategoriesOnly(): Int = db.withTransaction {
        val existingCats = db.categoryDao().getAllCategoriesOnce()
            .filter { !it.isArchived }
            .map { "${it.kind.name}:${it.name.trim().lowercase()}" }
            .toSet()

        val starterCategories = listOf(
            CategoryEntity(name = "Makan", kind = com.example.core.model.CategoryKind.PENGELUARAN, iconName = "food", colorHex = "#C24F68", isDefault = true),
            CategoryEntity(name = "Transport", kind = com.example.core.model.CategoryKind.PENGELUARAN, iconName = "car", colorHex = "#8E72E3", isDefault = true),
            CategoryEntity(name = "Tagihan", kind = com.example.core.model.CategoryKind.PENGELUARAN, iconName = "bolt", colorHex = "#6E56CF", isDefault = true),
            CategoryEntity(name = "Hiburan", kind = com.example.core.model.CategoryKind.PENGELUARAN, iconName = "gift", colorHex = "#A75EB8", isDefault = true),
            CategoryEntity(name = "Belanja", kind = com.example.core.model.CategoryKind.PENGELUARAN, iconName = "shop", colorHex = "#9B7438", isDefault = true),
            CategoryEntity(name = "Gaji", kind = com.example.core.model.CategoryKind.PEMASUKAN, iconName = "salary", colorHex = "#6E56CF", isDefault = true),
            CategoryEntity(name = "Bonus & Lainnya", kind = com.example.core.model.CategoryKind.PEMASUKAN, iconName = "gift", colorHex = "#7B61DA", isDefault = true)
        ).filter { "${it.kind.name}:${it.name.trim().lowercase()}" !in existingCats }

        if (starterCategories.isNotEmpty()) {
            db.categoryDao().insertAll(starterCategories)
        }
        starterCategories.size
    }

    // --- Gamifikasi Offline (XP, Level, Koin, Streak Freeze, Peti Harian, Toko) ---
    val gamificationProfile: Flow<GamificationProfileEntity?> = db.gamificationDao().observeProfile()
    val allGamificationEvents: Flow<List<GamificationEventEntity>> = db.gamificationDao().observeAllEvents()

    suspend fun ensureGamificationProfileAndStreak() = db.withTransaction {
        val today = todayIsoDate()
        val yesterday = shiftIsoDate(today, -1)
        val dayBefore = shiftIsoDate(today, -2)
        val existing = db.gamificationDao().getProfileOnce() ?: GamificationProfileEntity()

        var updated = existing
        // If user missed strictly 1 day (last active = day before yesterday) and holds a freeze, preserve streak
        if (existing.lastActiveDate == dayBefore && existing.currentAppStreak > 0) {
            if (existing.streakFreezes > 0) {
                updated = existing.copy(
                    streakFreezes = (existing.streakFreezes - 1).coerceAtLeast(0),
                    lastActiveDate = yesterday,
                    lastFreezeUsedDate = today,
                    updatedAt = System.currentTimeMillis()
                )
            } else {
                updated = existing.copy(
                    currentAppStreak = 0,
                    updatedAt = System.currentTimeMillis()
                )
            }
        } else if (existing.lastActiveDate.isNotBlank() && existing.lastActiveDate < dayBefore) {
            updated = existing.copy(
                currentAppStreak = 0,
                updatedAt = System.currentTimeMillis()
            )
        }
        db.gamificationDao().upsertProfile(updated)
    }

    private suspend fun awardGamificationLocked(
        eventType: String,
        xp: Int,
        coins: Int,
        maxPerDay: Int
    ): Boolean {
        val today = todayIsoDate()
        val countToday = db.gamificationDao().countEventsForDateAndType(today, eventType)
        if (countToday >= maxPerDay) return false

        val yesterday = shiftIsoDate(today, -1)
        val dayBefore = shiftIsoDate(today, -2)
        val profile = db.gamificationDao().getProfileOnce() ?: GamificationProfileEntity()

        var nextFreezes = profile.streakFreezes
        var nextFreezeUsedDate = profile.lastFreezeUsedDate
        val nextStreak = when {
            profile.lastActiveDate == today -> profile.currentAppStreak.coerceAtLeast(1)
            profile.lastActiveDate == yesterday -> profile.currentAppStreak + 1
            profile.lastActiveDate == dayBefore && profile.currentAppStreak > 0 && profile.streakFreezes > 0 -> {
                nextFreezes = (profile.streakFreezes - 1).coerceAtLeast(0)
                nextFreezeUsedDate = today
                profile.currentAppStreak + 1
            }
            else -> 1
        }
        val nextBestStreak = maxOf(profile.bestAppStreak, nextStreak)

        db.gamificationDao().insertEvent(
            GamificationEventEntity(
                eventDate = today,
                eventType = eventType,
                xpAwarded = xp,
                coinsAwarded = coins
            )
        )

        val monthKey = today.take(7)
        val monthXp = db.gamificationDao().sumXpForMonth("$monthKey%")
        val nextBestMonthXp = maxOf(profile.bestMonthlyXp, monthXp)
        val nextBestMonthKey = if (monthXp >= profile.bestMonthlyXp) monthKey else profile.bestMonthlyKey

        db.gamificationDao().upsertProfile(
            profile.copy(
                totalXp = profile.totalXp + xp,
                coins = profile.coins + coins,
                streakFreezes = nextFreezes,
                currentAppStreak = nextStreak,
                bestAppStreak = nextBestStreak,
                lastActiveDate = today,
                bestMonthlyXp = nextBestMonthXp,
                bestMonthlyKey = nextBestMonthKey,
                lastFreezeUsedDate = nextFreezeUsedDate,
                updatedAt = System.currentTimeMillis()
            )
        )
        return true
    }

    suspend fun openDailyChestDetailed(): DailyChestResult = db.withTransaction {
        val today = todayIsoDate()
        val profile = db.gamificationDao().getProfileOnce() ?: GamificationProfileEntity()
        if (profile.lastChestOpenedDate == today) {
            return@withTransaction DailyChestResult(
                comboXp = 0,
                coins = 0,
                gotFreeFreeze = false,
                chestProgress = profile.freezeChestProgress,
                alreadyOpened = true
            )
        }
        val xpToday = db.gamificationDao().sumXpForDate(today)
        val comboBonusXp = ((xpToday * 0.15).toInt()).coerceAtLeast(15)
        val coinReward = Random.nextInt(15, 51) // +15 to +50 Coins

        var nextChestProgress = profile.freezeChestProgress + 1
        var nextFreezes = profile.streakFreezes
        var gotFreeFreeze = false
        if (nextChestProgress >= GamificationEngine.CHESTS_FOR_FREE_FREEZE) {
            nextChestProgress = 0
            if (nextFreezes < GamificationEngine.MAX_STREAK_FREEZES) {
                nextFreezes += 1
                gotFreeFreeze = true
            }
        }

        db.gamificationDao().insertEvent(
            GamificationEventEntity(
                eventDate = today,
                eventType = GamificationEngine.EVENT_DAILY_CHEST,
                xpAwarded = comboBonusXp,
                coinsAwarded = coinReward
            )
        )

        val monthKey = today.take(7)
        val monthXp = db.gamificationDao().sumXpForMonth("$monthKey%")
        db.gamificationDao().upsertProfile(
            profile.copy(
                totalXp = profile.totalXp + comboBonusXp,
                coins = profile.coins + coinReward,
                streakFreezes = nextFreezes,
                freezeChestProgress = nextChestProgress,
                lastChestOpenedDate = today,
                bestMonthlyXp = maxOf(profile.bestMonthlyXp, monthXp),
                bestMonthlyKey = if (monthXp >= profile.bestMonthlyXp) monthKey else profile.bestMonthlyKey,
                updatedAt = System.currentTimeMillis()
            )
        )
        DailyChestResult(
            comboXp = comboBonusXp,
            coins = coinReward,
            gotFreeFreeze = gotFreeFreeze,
            chestProgress = nextChestProgress,
            alreadyOpened = false
        )
    }

    suspend fun openDailyChest(): String {
        val result = openDailyChestDetailed()
        return when {
            result.alreadyOpened -> "Peti Harian hari ini sudah dibuka."
            result.gotFreeFreeze -> "Peti dibuka! +${result.comboXp} XP Combo, +${result.coins} Koin & +1 Bonus Streak Freeze!"
            else -> "Peti dibuka! +${result.comboXp} XP Combo & +${result.coins} Koin (${result.chestProgress}/${GamificationEngine.CHESTS_FOR_FREE_FREEZE} menuju Bonus Streak Freeze)."
        }
    }

    // --- Developer Debug Helpers (strictly gated by ViewModel dev/email check) ---
    suspend fun debugAddXp(amount: Long) = db.withTransaction {
        val today = todayIsoDate()
        val monthKey = today.take(7)
        val profile = db.gamificationDao().getProfileOnce() ?: GamificationProfileEntity()
        val nextXp = (profile.totalXp + amount).coerceAtLeast(0L)
        if (amount > 0L) {
            db.gamificationDao().insertEvent(
                GamificationEventEntity(
                    eventDate = today,
                    eventType = "DEBUG_XP",
                    xpAwarded = amount.toInt(),
                    coinsAwarded = 0
                )
            )
        }
        val monthXp = db.gamificationDao().sumXpForMonth("$monthKey%")
        db.gamificationDao().upsertProfile(
            profile.copy(
                totalXp = nextXp,
                bestMonthlyXp = maxOf(profile.bestMonthlyXp, monthXp),
                bestMonthlyKey = if (monthXp >= profile.bestMonthlyXp) monthKey else profile.bestMonthlyKey,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun debugAddCoins(amount: Long) = db.withTransaction {
        val profile = db.gamificationDao().getProfileOnce() ?: GamificationProfileEntity()
        db.gamificationDao().upsertProfile(
            profile.copy(
                coins = (profile.coins + amount).coerceAtLeast(0L),
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun debugAddStreakFreeze() = db.withTransaction {
        val profile = db.gamificationDao().getProfileOnce() ?: GamificationProfileEntity()
        db.gamificationDao().upsertProfile(
            profile.copy(
                streakFreezes = (profile.streakFreezes + 1).coerceAtMost(GamificationEngine.MAX_STREAK_FREEZES),
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun debugResetDailyMissions() = db.withTransaction {
        val today = todayIsoDate()
        db.gamificationDao().deleteEventsForDate(today)
        val profile = db.gamificationDao().getProfileOnce() ?: GamificationProfileEntity()
        db.gamificationDao().upsertProfile(
            profile.copy(
                lastChestOpenedDate = "",
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun debugSimulateMissedDay(): String {
        val today = todayIsoDate()
        val dayBefore = shiftIsoDate(today, -2)
        db.withTransaction {
            val profile = db.gamificationDao().getProfileOnce() ?: GamificationProfileEntity()
            db.gamificationDao().upsertProfile(
                profile.copy(
                    currentAppStreak = profile.currentAppStreak.coerceAtLeast(1),
                    bestAppStreak = maxOf(profile.bestAppStreak, profile.currentAppStreak.coerceAtLeast(1)),
                    lastActiveDate = dayBefore,
                    lastFreezeUsedDate = "",
                    lastFreezeBannerDismissedDate = "",
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
        ensureGamificationProfileAndStreak()
        val after = db.gamificationDao().getProfileOnce() ?: GamificationProfileEntity()
        return if (after.lastFreezeUsedDate == today && after.currentAppStreak > 0) {
            "Simulasi sukses: Streak Freeze otomatis dipakai! Streak ${after.currentAppStreak}h aman (sisa ${after.streakFreezes}/3)."
        } else {
            "Simulasi selesai: tidak ada Freeze tersisa, streak di-reset ke ${after.currentAppStreak}h."
        }
    }

    suspend fun buyStreakFreeze(): Result<String> = db.withTransaction {
        val profile = db.gamificationDao().getProfileOnce() ?: GamificationProfileEntity()
        if (profile.streakFreezes >= GamificationEngine.MAX_STREAK_FREEZES) {
            return@withTransaction Result.failure(IllegalStateException("Stok Streak Freeze sudah penuh (maks. 3)."))
        }
        if (profile.coins < GamificationEngine.FREEZE_COST_COINS) {
            return@withTransaction Result.failure(IllegalStateException("Koin belum cukup (butuh ${GamificationEngine.FREEZE_COST_COINS} Koin)."))
        }
        db.gamificationDao().upsertProfile(
            profile.copy(
                coins = profile.coins - GamificationEngine.FREEZE_COST_COINS,
                streakFreezes = profile.streakFreezes + 1,
                updatedAt = System.currentTimeMillis()
            )
        )
        Result.success("Streak Freeze dibeli! Stok: ${profile.streakFreezes + 1}/${GamificationEngine.MAX_STREAK_FREEZES}.")
    }

    suspend fun unlockOrEquipCosmetic(itemId: String, costCoins: Long, isFrame: Boolean): Result<String> = db.withTransaction {
        val profile = db.gamificationDao().getProfileOnce() ?: GamificationProfileEntity()
        val unlocked = GamificationEngine.parseUnlockedCosmetics(profile.unlockedCosmeticsCsv).toMutableSet()
        if (itemId in unlocked) {
            if (isFrame) {
                db.gamificationDao().upsertProfile(
                    profile.copy(equippedFrame = itemId, updatedAt = System.currentTimeMillis())
                )
            }
            return@withTransaction Result.success("Kosmetik dipasang!")
        }
        if (profile.coins < costCoins) {
            return@withTransaction Result.failure(IllegalStateException("Koin belum cukup (butuh $costCoins Koin)."))
        }
        unlocked.add(itemId)
        db.gamificationDao().upsertProfile(
            profile.copy(
                coins = profile.coins - costCoins,
                unlockedCosmeticsCsv = unlocked.joinToString(","),
                equippedFrame = if (isFrame) itemId else profile.equippedFrame,
                updatedAt = System.currentTimeMillis()
            )
        )
        Result.success("Berhasil dibuka & dipasang!")
    }

    suspend fun dismissFreezeBanner() = db.withTransaction {
        val profile = db.gamificationDao().getProfileOnce() ?: return@withTransaction
        db.gamificationDao().upsertProfile(
            profile.copy(
                lastFreezeBannerDismissedDate = todayIsoDate(),
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    // --- Fresh Start (wipe all Room data atomically) ---
    suspend fun wipeAllUserData() {
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            db.clearAllTables()
        }
    }
}
