package com.example.ui.state

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.di.AppContainer
import com.example.core.model.AccountType
import com.example.core.model.AssetType
import com.example.core.model.CategoryKind
import com.example.core.model.DebtDirection
import com.example.core.model.DebtStatus
import com.example.core.model.PulsaSource
import com.example.core.model.SchedulePriority
import com.example.core.model.ThemeMode
import com.example.core.model.TransactionType
import com.example.core.model.TransferLabel
import com.example.core.util.formatDateTime
import com.example.core.util.moodEmojiAndLabel
import com.example.core.util.sanitizeIndonesianPhone
import com.example.core.util.todayIsoDate
import com.example.data.backup.BackupSummary
import com.example.data.import_pulsa.PulsaImportReport
import com.example.data.local.entity.AccountEntity
import com.example.data.local.entity.ActivityLogEntity
import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.DebtEntity
import com.example.data.local.entity.DebtPaymentEntity
import com.example.data.local.entity.HabitEntity
import com.example.data.local.entity.InvestmentEntity
import com.example.data.local.entity.JournalEntryEntity
import com.example.data.local.entity.MoodLogEntity
import com.example.data.local.entity.PulsaTransactionEntity
import com.example.data.local.entity.ScheduleEntity
import com.example.data.local.entity.TransactionEntity
import com.example.domain.usecase.BalanceCalculator
import com.example.notification.HabitAlarmScheduler
import com.example.notification.ScheduleReminderScheduler
import com.example.security.PinHasher
import com.example.widget.WidgetUpdater
import kotlin.math.roundToLong
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class LifeLedgerViewModel(private val container: AppContainer) : ViewModel() {
    private val repo = container.repository
    private val prefsStore = container.preferencesStore

    private val _toastMessage = MutableSharedFlow<String>()
    val toastMessage: SharedFlow<String> = _toastMessage.asSharedFlow()

    private val _pulsaImportReport = MutableStateFlow<PulsaImportReport?>(null)
    val pulsaImportReport: StateFlow<PulsaImportReport?> = _pulsaImportReport.asStateFlow()

    private val _showPulsaPriceReview = MutableStateFlow(false)
    val showPulsaPriceReview: StateFlow<Boolean> = _showPulsaPriceReview.asStateFlow()

    private val financeFlow = combine(
        repo.activeAccounts,
        repo.activeCategories,
        repo.allTransactions,
        repo.allPulsaTransactions,
        repo.allDebts,
        repo.allDebtPayments,
        repo.allInvestments
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val accounts = values[0] as List<AccountEntity>
        @Suppress("UNCHECKED_CAST")
        val categories = values[1] as List<CategoryEntity>
        @Suppress("UNCHECKED_CAST")
        val transactions = values[2] as List<TransactionEntity>
        @Suppress("UNCHECKED_CAST")
        val pulsa = values[3] as List<PulsaTransactionEntity>
        @Suppress("UNCHECKED_CAST")
        val debts = values[4] as List<DebtEntity>
        @Suppress("UNCHECKED_CAST")
        val debtPayments = values[5] as List<DebtPaymentEntity>
        @Suppress("UNCHECKED_CAST")
        val investments = values[6] as List<InvestmentEntity>

        FinanceSnapshot(
            accounts = accounts,
            categories = categories,
            transactions = transactions,
            pulsaTransactions = pulsa,
            debts = debts,
            debtPayments = debtPayments,
            investments = investments,
            balances = BalanceCalculator.calculate(accounts, transactions)
        )
    }

    private val lifeFlow = combine(
        repo.allMoods,
        repo.latestMoodToday(),
        repo.allActivities,
        repo.allSchedules,
        repo.upcomingSchedules(3),
        repo.activeHabits,
        repo.allHabitLogs,
        repo.allJournalEntries
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        LifeSnapshot(
            moods = values[0] as List<MoodLogEntity>,
            latestMoodToday = values[1] as MoodLogEntity?,
            activities = values[2] as List<ActivityLogEntity>,
            schedules = values[3] as List<ScheduleEntity>,
            upcomingSchedules = values[4] as List<ScheduleEntity>,
            habits = values[5] as List<HabitEntity>,
            habitLogs = values[6] as List<com.example.data.local.entity.HabitLogEntity>,
            journals = values[7] as List<JournalEntryEntity>
        )
    }

    val uiState: StateFlow<MainUiState> = combine(
        financeFlow,
        lifeFlow,
        prefsStore.preferences
    ) { finance, life, prefs ->
        MainUiState(finance = finance, life = life, prefs = prefs, isLoaded = true)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = MainUiState()
    )

    // --- Preferences ---
    fun togglePrivacyMode() = viewModelScope.launch {
        prefsStore.setPrivacyEnabled(!uiState.value.prefs.isPrivacyEnabled)
    }

    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch {
        prefsStore.setThemeMode(mode)
    }

    fun setHabitReminder(enabled: Boolean) = viewModelScope.launch {
        prefsStore.setHabitReminder(enabled)
    }

    fun setScheduleReminder(enabled: Boolean) = viewModelScope.launch {
        prefsStore.setScheduleReminder(enabled)
    }

    fun setJournalReminder(enabled: Boolean) = viewModelScope.launch {
        prefsStore.setJournalReminder(enabled)
    }

    fun setWidgetMaskBalances(enabled: Boolean) = viewModelScope.launch {
        prefsStore.setWidgetMaskBalances(enabled)
        WidgetUpdater.refreshAll(container.appContext)
    }

    fun saveNewPin(pin: String) = viewModelScope.launch {
        if (pin.length != 6 || !pin.all { it.isDigit() }) {
            _toastMessage.emit("PIN harus terdiri dari 6 angka.")
            return@launch
        }
        val salt = PinHasher.generateSalt()
        val hash = PinHasher.hashPin(pin, salt)
        prefsStore.savePin(hash = hash, salt = salt, enableLock = true)
        _toastMessage.emit("Kunci PIN berhasil diaktifkan.")
    }

    fun setAppLockEnabled(enabled: Boolean) = viewModelScope.launch {
        if (enabled && uiState.value.prefs.pinHash.isBlank()) {
            _toastMessage.emit("Atur PIN 6 digit terlebih dahulu.")
            return@launch
        }
        prefsStore.setAppLockEnabled(enabled)
    }

    fun setBiometricEnabled(enabled: Boolean) = viewModelScope.launch {
        if (enabled && uiState.value.prefs.pinHash.isBlank()) {
            _toastMessage.emit("Aktifkan PIN sebagai cadangan biometrik terlebih dahulu.")
            return@launch
        }
        prefsStore.setBiometricEnabled(enabled)
    }

    fun removePin() = viewModelScope.launch {
        prefsStore.clearPin()
        _toastMessage.emit("PIN dan kunci aplikasi dinonaktifkan.")
    }

    // --- Backup & Restore ---
    fun exportBackup(uri: Uri) = viewModelScope.launch {
        container.backupManager.exportToUri(uri)
            .onSuccess { summary: BackupSummary ->
                prefsStore.setLastBackupAt(System.currentTimeMillis())
                _toastMessage.emit("Backup berhasil: ${summary.totalRecords} data tersimpan.")
            }
            .onFailure {
                _toastMessage.emit("Backup gagal: ${it.localizedMessage ?: "terjadi kesalahan"}")
            }
    }

    fun restoreBackup(uri: Uri) = viewModelScope.launch {
        container.backupManager.restoreFromUri(uri)
            .onSuccess { summary: BackupSummary ->
                HabitAlarmScheduler.rescheduleAllActiveAlarms(container.appContext)
                ScheduleReminderScheduler.rescheduleAllActive(container.appContext)
                WidgetUpdater.refreshAll(container.appContext)
                _toastMessage.emit("Restore berhasil: ${summary.totalRecords} data dipulihkan.")
            }
            .onFailure {
                _toastMessage.emit("Restore gagal: ${it.localizedMessage ?: "file tidak valid"}")
            }
    }

    // --- Real Pulsa Excel Import & Review Harga Jual ---
    fun importPulsaExcel(uri: Uri) = viewModelScope.launch {
        val existingIds = repo.getAllPulsaExternalIds()
        val businessAccId = uiState.value.finance.accounts.firstOrNull { it.type == AccountType.BISNIS }?.id
        container.pulsaImportCoordinator.parseExcelFile(uri, existingIds, businessAccId)
            .onSuccess { report ->
                if (report.importedItems.isNotEmpty()) {
                    repo.importPulsaBatch(report.importedItems)
                    _showPulsaPriceReview.value = true
                }
                _pulsaImportReport.value = report
            }
            .onFailure {
                _toastMessage.emit("Gagal membaca Excel/CSV: ${it.localizedMessage ?: "format tidak didukung"}")
            }
    }

    fun dismissPulsaImportReport() {
        _pulsaImportReport.value = null
    }

    fun openPulsaPriceReview() {
        _showPulsaPriceReview.value = true
    }

    fun dismissPulsaPriceReview() {
        _showPulsaPriceReview.value = false
    }

    fun applyPulsaSellPrices(updates: List<PulsaTransactionEntity>) = viewModelScope.launch {
        if (updates.isEmpty()) return@launch
        repo.updatePulsaSellPrices(updates)
        _showPulsaPriceReview.value = false
        _toastMessage.emit("${updates.size} harga jual pulsa tersimpan & laba diperbarui.")
    }

    fun changePulsaStatus(pulsaId: Long, newStatus: String, refundAccountId: Long?) = viewModelScope.launch {
        val msg = repo.changePulsaStatus(pulsaId, newStatus, refundAccountId)
        WidgetUpdater.refreshAll(container.appContext)
        _toastMessage.emit(msg)
    }

    // --- Accounts CRUD ---
    fun saveAccount(
        id: Long = 0L,
        name: String,
        type: AccountType,
        initialBalance: Long,
        iconName: String,
        colorHex: String
    ) = viewModelScope.launch {
        repo.saveAccount(
            AccountEntity(
                id = id,
                name = name.trim(),
                type = type,
                initialBalance = initialBalance,
                iconName = iconName,
                colorHex = colorHex
            )
        )
        WidgetUpdater.refreshAll(container.appContext)
        _toastMessage.emit(if (id == 0L) "Rekening ditambahkan." else "Rekening diperbarui.")
    }

    fun archiveAccount(id: Long) = viewModelScope.launch {
        repo.deleteOrArchiveAccount(id)
        WidgetUpdater.refreshAll(container.appContext)
        _toastMessage.emit("Rekening diarsipkan.")
    }

    // --- Categories CRUD ---
    fun saveCategory(
        id: Long = 0L,
        name: String,
        kind: CategoryKind,
        iconName: String,
        colorHex: String
    ) = viewModelScope.launch {
        repo.saveCategory(
            CategoryEntity(
                id = id,
                name = name.trim(),
                kind = kind,
                iconName = iconName,
                colorHex = colorHex
            )
        )
        _toastMessage.emit(if (id == 0L) "Kategori ditambahkan." else "Kategori diperbarui.")
    }

    fun archiveCategory(id: Long) = viewModelScope.launch {
        repo.deleteOrArchiveCategory(id)
        _toastMessage.emit("Kategori dihapus.")
    }

    // --- Transactions ---
    fun saveTransaction(
        id: Long = 0L,
        type: TransactionType,
        transferLabel: TransferLabel = TransferLabel.NORMAL,
        amount: Long,
        accountId: Long,
        toAccountId: Long? = null,
        categoryId: Long? = null,
        title: String,
        note: String = "",
        occurredAt: Long = System.currentTimeMillis(),
        adminFeeAmount: Long = 0L,
        adminFeeType: String = "FIXED",
        adminFeeRate: Double = 0.0
    ) = viewModelScope.launch {
        val effectiveFee = if (type == TransactionType.TRANSFER) adminFeeAmount.coerceIn(0L, amount) else 0L
        repo.saveTransaction(
            TransactionEntity(
                id = id,
                type = type,
                transferLabel = transferLabel,
                amount = amount,
                accountId = accountId,
                toAccountId = toAccountId,
                categoryId = categoryId,
                title = title.trim().ifEmpty {
                    if (type == TransactionType.TRANSFER) transferLabel.label else type.label
                },
                note = note.trim(),
                occurredAt = occurredAt,
                adminFeeAmount = effectiveFee,
                adminFeeType = if (type == TransactionType.TRANSFER) adminFeeType else "FIXED",
                adminFeeRate = if (type == TransactionType.TRANSFER && adminFeeType == "PERCENT") adminFeeRate else 0.0
            )
        )
        WidgetUpdater.refreshAll(container.appContext)
        _toastMessage.emit(
            if (id == 0L) "Transaksi tersimpan & saldo diperbarui."
            else "Transaksi diperbarui & saldo dihitung ulang."
        )
    }

    fun deleteTransaction(id: Long) = viewModelScope.launch {
        repo.deleteTransaction(id)
        WidgetUpdater.refreshAll(container.appContext)
        _toastMessage.emit("Transaksi dihapus & saldo dihitung ulang.")
    }

    // --- Pulsa ---
    fun savePulsa(
        externalId: String,
        product: String,
        provider: String,
        nominal: String,
        customerId: String,
        phoneNumber: String,
        price: Long,
        costPrice: Long?,
        paymentMethod: String,
        status: String,
        accountId: Long?
    ) = viewModelScope.launch {
        val now = System.currentTimeMillis()
        repo.savePulsaTransaction(
            PulsaTransactionEntity(
                externalId = externalId.trim().ifEmpty { "PL-${now % 1_000_000}" },
                product = product.trim(),
                provider = provider.trim(),
                nominal = nominal.trim(),
                customerId = customerId.trim(),
                phoneNumber = phoneNumber.trim(),
                price = price,
                costPrice = costPrice,
                paymentMethod = paymentMethod.trim().ifEmpty { "Tunai" },
                transactionDate = now,
                rawDateText = formatDateTime(now),
                status = status,
                accountId = accountId,
                source = PulsaSource.MANUAL
            )
        )
        _toastMessage.emit("Transaksi pulsa tersimpan.")
    }

    fun updatePulsaDetail(updated: PulsaTransactionEntity, refundAccountId: Long?) = viewModelScope.launch {
        val msg = repo.updatePulsaDetail(updated, refundAccountId)
        WidgetUpdater.refreshAll(container.appContext)
        _toastMessage.emit(msg)
    }

    fun deletePulsa(id: Long) = viewModelScope.launch {
        repo.deletePulsaTransaction(id)
        WidgetUpdater.refreshAll(container.appContext)
        _toastMessage.emit("Transaksi pulsa dihapus.")
    }

    // --- Debts ---
    fun saveDebt(
        direction: DebtDirection,
        personName: String,
        principalAmount: Long,
        note: String,
        accountId: Long?,
        phoneNumber: String = ""
    ) = viewModelScope.launch {
        val cleanPhone = if (direction == DebtDirection.PIUTANG) sanitizeIndonesianPhone(phoneNumber) else ""
        repo.saveDebt(
            DebtEntity(
                direction = direction,
                personName = personName.trim(),
                principalAmount = principalAmount,
                paidAmount = 0L,
                status = DebtStatus.BELUM_LUNAS,
                accountId = accountId,
                note = note.trim(),
                phoneNumber = cleanPhone
            )
        )
        _toastMessage.emit("Catatan ${direction.label.lowercase()} tersimpan.")
    }

    fun updateDebtDetail(
        debt: DebtEntity,
        personName: String,
        principalAmount: Long,
        createdAt: Long,
        dueDate: Long?,
        note: String,
        phoneNumber: String
    ) = viewModelScope.launch {
        repo.updateDebtDetail(debt, personName, principalAmount, createdAt, dueDate, note, phoneNumber)
        _toastMessage.emit("Detail ${debt.direction.label.lowercase()} diperbarui.")
    }

    fun recordDebtPayment(
        debt: DebtEntity,
        amount: Long,
        accountId: Long? = debt.accountId,
        note: String = ""
    ) = viewModelScope.launch {
        if (amount <= 0L) return@launch
        repo.recordDebtPayment(debt, amount, accountId, note)
        WidgetUpdater.refreshAll(container.appContext)
        val remaining = (debt.principalAmount - debt.paidAmount - amount).coerceAtLeast(0L)
        _toastMessage.emit(if (remaining == 0L) "${debt.personName} lunas!" else "Cicilan dicatat & saldo diperbarui.")
    }

    fun addDebtPrincipal(debt: DebtEntity, extraAmount: Long, note: String = "") = viewModelScope.launch {
        if (extraAmount <= 0L) return@launch
        repo.addDebtPrincipal(debt, extraAmount, note)
        _toastMessage.emit("Nominal ${debt.direction.label.lowercase()} ditambah.")
    }

    fun deleteDebt(id: Long) = viewModelScope.launch {
        repo.deleteDebt(id)
        _toastMessage.emit("Catatan dihapus.")
    }

    // --- Investments ---
    fun saveInvestment(
        assetName: String,
        assetType: AssetType,
        units: Double,
        averageBuyPrice: Long,
        currentPrice: Long,
        accountId: Long?,
        note: String
    ) = viewModelScope.launch {
        repo.saveInvestment(
            InvestmentEntity(
                assetName = assetName.trim(),
                assetType = assetType,
                units = units,
                averageBuyPrice = averageBuyPrice,
                currentPrice = currentPrice,
                accountId = accountId,
                note = note.trim()
            )
        )
        _toastMessage.emit("Aset investasi tersimpan.")
    }

    fun saveInvestmentTotalModal(
        assetName: String,
        assetType: AssetType,
        units: Double,
        totalModalBeli: Long,
        currentUnitPrice: Long? = null,
        accountId: Long? = null,
        note: String = ""
    ) = viewModelScope.launch {
        if (units <= 0.0 || totalModalBeli <= 0L) return@launch
        val avgPrice = (totalModalBeli.toDouble() / units).roundToLong().coerceAtLeast(1L)
        val current = currentUnitPrice?.takeIf { it > 0L } ?: avgPrice
        repo.saveInvestment(
            InvestmentEntity(
                assetName = assetName.trim(),
                assetType = assetType,
                units = units,
                averageBuyPrice = avgPrice,
                currentPrice = current,
                accountId = accountId,
                note = note.trim()
            )
        )
        _toastMessage.emit("Aset investasi ditambahkan.")
    }

    fun updateInvestmentPrice(asset: InvestmentEntity, newUnitPrice: Long) = viewModelScope.launch {
        if (newUnitPrice <= 0L) return@launch
        repo.saveInvestment(asset.copy(currentPrice = newUnitPrice, updatedAt = System.currentTimeMillis()))
        _toastMessage.emit("Harga terkini ${asset.assetName} diperbarui.")
    }

    fun deleteInvestment(id: Long) = viewModelScope.launch {
        repo.deleteInvestment(id)
        _toastMessage.emit("Aset dihapus.")
    }

    // --- Mood (Maksimal 1x sehari) ---
    fun addMood(level: Int, tags: String, note: String) = viewModelScope.launch {
        val (_, label) = moodEmojiAndLabel(level)
        val wasUpdated = repo.upsertMoodForDate(
            MoodLogEntity(
                moodLevel = level,
                moodLabel = label,
                tags = tags.trim(),
                note = note.trim(),
                logDate = todayIsoDate()
            )
        )
        _toastMessage.emit(
            if (wasUpdated) "Mood hari ini diperbarui."
            else "Mood hari ini dicatat."
        )
    }

    fun deleteMood(id: Long) = viewModelScope.launch {
        repo.deleteMood(id)
    }

    // --- Activity Log ---
    fun addActivity(title: String, category: String, durationMinutes: Int, note: String) = viewModelScope.launch {
        repo.addActivity(
            ActivityLogEntity(
                title = title.trim(),
                category = category.trim().ifEmpty { "Umum" },
                durationMinutes = durationMinutes.coerceAtLeast(1),
                note = note.trim(),
                logDate = todayIsoDate()
            )
        )
        _toastMessage.emit("Aktivitas tercatat.")
    }

    fun deleteActivity(id: Long) = viewModelScope.launch {
        repo.deleteActivity(id)
    }

    // --- Schedules ---
    fun addSchedule(
        title: String,
        description: String,
        startTimeMillis: Long,
        priority: SchedulePriority,
        reminderMinutesBefore: Int? = 30
    ) = viewModelScope.launch {
        val draft = ScheduleEntity(
            title = title.trim(),
            description = description.trim(),
            startTime = startTimeMillis,
            priority = priority,
            reminderMinutesBefore = reminderMinutesBefore
        )
        val newId = repo.saveSchedule(draft)
        val saved = draft.copy(id = newId)
        val scheduled = if (reminderMinutesBefore != null) {
            ScheduleReminderScheduler.scheduleReminder(container.appContext, saved)
        } else {
            false
        }
        _toastMessage.emit(
            when {
                reminderMinutesBefore == null -> "Jadwal ditambahkan."
                scheduled -> "Jadwal & pengingat aktif disetel."
                else -> "Jadwal ditambahkan (waktu pengingat sudah lewat)."
            }
        )
    }

    fun toggleScheduleCompleted(id: Long, completed: Boolean) = viewModelScope.launch {
        repo.toggleScheduleCompleted(id, completed)
        if (completed) {
            ScheduleReminderScheduler.cancelReminder(container.appContext, id)
        } else {
            repo.getScheduleById(id)?.let { sch ->
                ScheduleReminderScheduler.scheduleReminder(container.appContext, sch)
            }
        }
    }

    fun deleteSchedule(id: Long) = viewModelScope.launch {
        ScheduleReminderScheduler.cancelReminder(container.appContext, id)
        repo.deleteSchedule(id)
    }

    // --- Habits ---
    fun addHabit(
        name: String,
        description: String,
        iconName: String,
        colorHex: String,
        targetPerWeek: Int,
        targetPeriod: String = "DAILY",
        targetCount: Int = 1
    ) = viewModelScope.launch {
        val safeCount = targetCount.coerceAtLeast(1)
        val safePeriod = targetPeriod.uppercase().takeIf { it in setOf("DAILY", "WEEKLY", "MONTHLY") } ?: "DAILY"
        repo.saveHabit(
            HabitEntity(
                name = name.trim(),
                description = description.trim(),
                iconName = iconName,
                colorHex = colorHex,
                targetPerWeek = if (safePeriod == "WEEKLY") safeCount.coerceIn(1, 7) else targetPerWeek.coerceIn(1, 7),
                targetPeriod = safePeriod,
                targetCount = safeCount
            )
        )
        WidgetUpdater.refreshAll(container.appContext)
        _toastMessage.emit("Kebiasaan baru ditambahkan.")
    }

    fun updateHabitTarget(
        habitId: Long,
        name: String,
        description: String,
        targetPeriod: String,
        targetCount: Int
    ) = viewModelScope.launch {
        repo.updateHabitTarget(habitId, name, description, targetPeriod, targetCount)
        WidgetUpdater.refreshAll(container.appContext)
        _toastMessage.emit("Kebiasaan diperbarui.")
    }

    fun incrementHabitProgress(habitId: Long, isoDate: String = todayIsoDate()) = viewModelScope.launch {
        val (progress, reached) = repo.incrementHabitProgress(habitId, isoDate)
        WidgetUpdater.refreshAll(container.appContext)
        val habit = uiState.value.life.habits.firstOrNull { it.id == habitId }
        if (habit != null && habit.targetPeriod == "DAILY" && progress == habit.targetCount.coerceAtLeast(1) && reached) {
            _toastMessage.emit("Target ${habit.name} tercapai! Streak aman! 🔥")
        }
    }

    fun toggleHabitForDate(habitId: Long, isoDate: String = todayIsoDate()) = viewModelScope.launch {
        repo.toggleHabitForDate(habitId, isoDate)
        WidgetUpdater.refreshAll(container.appContext)
    }

    fun toggleHabitToday(habitId: Long) = toggleHabitForDate(habitId, todayIsoDate())

    fun toggleFreezeForDate(habitId: Long, isoDate: String) = viewModelScope.launch {
        val changed = repo.toggleFreezeForDate(habitId, isoDate)
        if (changed) {
            WidgetUpdater.refreshAll(container.appContext)
            _toastMessage.emit("Status Streak Freeze diperbarui untuk $isoDate.")
        } else {
            _toastMessage.emit("Tidak bisa memakai Freeze (token habis atau hari sudah selesai).")
        }
    }

    fun addFreezeToken(habitId: Long) = viewModelScope.launch {
        repo.addFreezeToken(habitId)
        _toastMessage.emit("Token Streak Freeze +1 ditambahkan.")
    }

    fun saveHabitAlarm(
        habit: HabitEntity,
        reminderTime: String,
        alarmEnabled: Boolean,
        alarmRepeatDays: String,
        alarmSoundEnabled: Boolean,
        alarmVibrateEnabled: Boolean
    ) = viewModelScope.launch {
        val updated = repo.updateHabitAlarm(
            habitId = habit.id,
            reminderTime = reminderTime,
            alarmEnabled = alarmEnabled,
            alarmRepeatDays = alarmRepeatDays,
            alarmSoundEnabled = alarmSoundEnabled,
            alarmVibrateEnabled = alarmVibrateEnabled
        )
        if (updated != null && alarmEnabled) {
            HabitAlarmScheduler.scheduleHabitAlarm(container.appContext, updated)
            val daysLabel = HabitAlarmScheduler.formatRepeatDaysLabel(alarmRepeatDays)
            _toastMessage.emit("Alarm disetel pukul $reminderTime ($daysLabel).")
        } else {
            HabitAlarmScheduler.cancelHabitAlarm(container.appContext, habit.id)
            _toastMessage.emit("Alarm kebiasaan dinonaktifkan.")
        }
    }

    fun deleteHabit(id: Long) = viewModelScope.launch {
        HabitAlarmScheduler.cancelHabitAlarm(container.appContext, id)
        repo.deleteHabit(id)
        WidgetUpdater.refreshAll(container.appContext)
    }

    // --- Journal ---
    fun saveJournal(
        existingId: Long,
        entryDate: String,
        title: String,
        content: String,
        gratitudeNote: String,
        moodLevel: Int?,
        tags: String
    ) = viewModelScope.launch {
        repo.saveJournalEntry(
            JournalEntryEntity(
                id = existingId,
                entryDate = entryDate,
                title = title.trim().ifEmpty { "Refleksi $entryDate" },
                content = content.trim(),
                gratitudeNote = gratitudeNote.trim(),
                moodLevel = moodLevel,
                tags = tags.trim()
            )
        )
        WidgetUpdater.refreshAll(container.appContext)
        _toastMessage.emit("Jurnal tersimpan untuk $entryDate.")
    }

    fun deleteJournal(id: Long) = viewModelScope.launch {
        repo.deleteJournalEntry(id)
        WidgetUpdater.refreshAll(container.appContext)
        _toastMessage.emit("Entri jurnal dihapus.")
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return LifeLedgerViewModel(container) as T
            }
        }
    }
}
