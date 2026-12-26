package com.example.ui.state

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.core.di.AppContainer
import com.example.core.model.AccentPalette
import com.example.core.model.AccountType
import com.example.core.model.AssetType
import com.example.core.model.CategoryKind
import com.example.core.model.DebtDirection
import com.example.core.model.DebtStatus
import com.example.core.model.FontScaleOption
import com.example.core.model.PulsaSource
import com.example.core.model.SchedulePriority
import com.example.core.model.ThemeMode
import com.example.core.model.TransactionType
import com.example.core.model.TransferLabel
import com.example.core.util.DailySummaryBuilder
import com.example.core.util.DailySummaryData
import com.example.core.util.formatDateTime
import com.example.core.util.formatRupiah
import com.example.core.util.moodEmojiAndLabel
import com.example.core.util.sanitizeIndonesianPhone
import com.example.core.util.todayIsoDate
import com.example.data.backup.BackupSummary
import com.example.data.export.JournalTextExporter
import com.example.data.export.MonthlyReportData
import com.example.data.export.MonthlyReportExporter
import com.example.data.import_pulsa.PulsaImportReport
import com.example.data.local.entity.AccountEntity
import com.example.data.local.entity.ActivityLogEntity
import com.example.data.local.entity.CategoryBudgetEntity
import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.CustomerNoteEntity
import com.example.data.local.entity.DebtEntity
import com.example.data.local.entity.DebtPaymentEntity
import com.example.data.local.entity.HabitEntity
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
import com.example.data.social.CustomSticker
import com.example.data.social.CustomStickerStore
import com.example.data.social.MediaUploadItem
import com.example.data.social.RemoteChatMessage
import com.example.data.social.RemoteChatSummary
import com.example.data.social.RemoteDailyMoment
import com.example.data.social.RemoteFriendEntry
import com.example.data.social.RemoteFriendRequest
import com.example.data.social.RemoteSplitBill
import com.example.data.social.SocialConstants
import com.example.data.social.SocialMediaHelper
import com.example.data.social.SocialUiState
import com.example.data.social.friendlyFirestoreMessage
import com.example.data.update.AppUpdateInfo
import com.example.domain.repository.DailyChestResult
import com.example.domain.usecase.BalanceCalculator
import com.example.domain.usecase.GamificationEngine
import com.example.domain.usecase.RewardShopItem
import com.example.notification.HabitAlarmScheduler
import com.example.notification.ScheduleReminderScheduler
import com.example.notification.SocialNotificationHelper
import com.example.security.PinHasher
import com.example.widget.WidgetUpdater
import com.example.worker.AutoBackupScheduler
import com.example.worker.DailySummaryScheduler
import com.example.worker.RecurringBillReminderScheduler
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.messaging.FirebaseMessaging
import java.io.File
import kotlin.math.roundToLong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

class LifeLedgerViewModel(private val container: AppContainer) : ViewModel() {
    private val repo = container.repository
    private val prefsStore = container.preferencesStore

    private val _toastMessage = MutableSharedFlow<String>()
    val toastMessage: SharedFlow<String> = _toastMessage.asSharedFlow()

    private val _pulsaImportReport = MutableStateFlow<PulsaImportReport?>(null)
    val pulsaImportReport: StateFlow<PulsaImportReport?> = _pulsaImportReport.asStateFlow()

    private val _showPulsaPriceReview = MutableStateFlow(false)
    val showPulsaPriceReview: StateFlow<Boolean> = _showPulsaPriceReview.asStateFlow()

    private val _chestClaimResult = MutableStateFlow<DailyChestResult?>(null)
    val chestClaimResult: StateFlow<DailyChestResult?> = _chestClaimResult.asStateFlow()

    private val _availableUpdate = MutableStateFlow<AppUpdateInfo?>(null)
    val availableUpdate: StateFlow<AppUpdateInfo?> = _availableUpdate.asStateFlow()

    private val socialRepo by lazy { container.socialRepository }
    private val chatSplitRepo by lazy { container.chatSplitBillRepository }

    private val _socialState = MutableStateFlow(SocialUiState())
    val socialState: StateFlow<SocialUiState> = _socialState.asStateFlow()

    private val _splitBills = MutableStateFlow<List<RemoteSplitBill>>(emptyList())
    val splitBills: StateFlow<List<RemoteSplitBill>> = _splitBills.asStateFlow()

    private val _activeChatFriend = MutableStateFlow<RemoteFriendEntry?>(null)
    val activeChatFriend: StateFlow<RemoteFriendEntry?> = _activeChatFriend.asStateFlow()

    private val _activeChatMessages = MutableStateFlow<List<RemoteChatMessage>>(emptyList())
    val activeChatMessages: StateFlow<List<RemoteChatMessage>> = _activeChatMessages.asStateFlow()

    private val _chatError = MutableStateFlow<String?>(null)
    val chatError: StateFlow<String?> = _chatError.asStateFlow()

    private val _friendLastReadAtMillis = MutableStateFlow<Long?>(null)
    val friendLastReadAtMillis: StateFlow<Long?> = _friendLastReadAtMillis.asStateFlow()

    private val _pendingChatUploads = MutableStateFlow<List<MediaUploadItem>>(emptyList())
    val pendingChatUploads: StateFlow<List<MediaUploadItem>> = _pendingChatUploads.asStateFlow()

    private val _chatSummaries = MutableStateFlow<List<RemoteChatSummary>>(emptyList())
    val chatSummaries: StateFlow<List<RemoteChatSummary>> = _chatSummaries.asStateFlow()

    private val _dailyMoments = MutableStateFlow<List<RemoteDailyMoment>>(emptyList())
    val dailyMoments: StateFlow<List<RemoteDailyMoment>> = _dailyMoments.asStateFlow()

    private val _isUploadingMoment = MutableStateFlow(false)
    val isUploadingMoment: StateFlow<Boolean> = _isUploadingMoment.asStateFlow()

    private val _momentUploadProgress = MutableStateFlow(0f)
    val momentUploadProgress: StateFlow<Float> = _momentUploadProgress.asStateFlow()

    private var friendsObserveJob: Job? = null
    private var friendRequestsObserveJob: Job? = null
    private var splitBillsObserveJob: Job? = null
    private var dailyMomentsObserveJob: Job? = null
    private var friendTransfersObserveJob: Job? = null
    private var chatSummariesObserveJob: Job? = null
    private var chatMessagesObserveJob: Job? = null
    private var chatReadObserveJob: Job? = null
    private var seenIncomingRequestIds: MutableSet<String> = mutableSetOf()
    private var hasLoadedInitialRequests: Boolean = false
    private var lastChatSummaryTimestamps: MutableMap<String, Long> = mutableMapOf()
    private var hasLoadedInitialChatSummaries: Boolean = false
    private var lastSyncedStatsSignature: String = ""
    private var authStateListener: FirebaseAuth.AuthStateListener? = null
    private var activeAuth: FirebaseAuth? = null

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

    private val phase5Flow = combine(
        repo.allCustomerNotes,
        repo.allSavingGoals,
        repo.allCategoryBudgets,
        repo.allRecurringBills,
        repo.allPulsaCostHistory,
        repo.pendingNotificationDrafts,
        repo.allTransferPresets
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        Phase5Bundle(
            customerNotes = values[0] as List<CustomerNoteEntity>,
            savingGoals = values[1] as List<SavingGoalEntity>,
            categoryBudgets = values[2] as List<CategoryBudgetEntity>,
            recurringBills = values[3] as List<RecurringBillEntity>,
            pulsaCostHistory = values[4] as List<PulsaCostHistoryEntity>,
            notificationDrafts = values[5] as List<NotificationTxDraftEntity>,
            transferPresets = values[6] as List<TransferPresetEntity>
        )
    }

    private val gamificationFlow = combine(
        repo.gamificationProfile,
        repo.allGamificationEvents
    ) { profile, events ->
        GamificationSnapshot(
            profile = profile ?: GamificationProfileEntity(),
            events = events
        )
    }

    val uiState: StateFlow<MainUiState> = combine(
        financeFlow,
        lifeFlow,
        phase5Flow,
        gamificationFlow,
        prefsStore.preferences
    ) { finance, life, p5, gamification, prefs ->
        MainUiState(
            finance = finance.copy(
                customerNotes = p5.customerNotes,
                savingGoals = p5.savingGoals,
                categoryBudgets = p5.categoryBudgets,
                recurringBills = p5.recurringBills,
                pulsaCostHistory = p5.pulsaCostHistory,
                notificationDrafts = p5.notificationDrafts,
                transferPresets = p5.transferPresets
            ),
            life = life,
            gamification = gamification,
            prefs = prefs,
            isLoaded = true
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = MainUiState()
    )

    private data class Phase5Bundle(
        val customerNotes: List<CustomerNoteEntity>,
        val savingGoals: List<SavingGoalEntity>,
        val categoryBudgets: List<CategoryBudgetEntity>,
        val recurringBills: List<RecurringBillEntity>,
        val pulsaCostHistory: List<PulsaCostHistoryEntity>,
        val notificationDrafts: List<NotificationTxDraftEntity>,
        val transferPresets: List<TransferPresetEntity>
    )

    // --- Preferences ---
    fun togglePrivacyMode() = viewModelScope.launch {
        prefsStore.setPrivacyEnabled(!uiState.value.prefs.isPrivacyEnabled)
    }

    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch {
        prefsStore.setThemeMode(mode)
    }

    fun setAccentPalette(palette: AccentPalette) = viewModelScope.launch {
        prefsStore.setAccentPalette(palette)
    }

    fun setFontScale(option: FontScaleOption) = viewModelScope.launch {
        prefsStore.setFontScale(option)
    }

    fun setDailySummaryNotifEnabled(enabled: Boolean) = viewModelScope.launch {
        prefsStore.setDailySummaryNotifEnabled(enabled)
        DailySummaryScheduler.applySchedule(container.appContext, enabled)
        _toastMessage.emit(
            if (enabled) "Notifikasi Rekap Harian (21:00) diaktifkan."
            else "Notifikasi Rekap Harian dinonaktifkan."
        )
    }

    fun insertDailySummaryToJournal(summary: DailySummaryData) = viewModelScope.launch {
        val recapText = DailySummaryBuilder.formatAsPlainText(summary)
        val existing = uiState.value.life.journals.firstOrNull { it.entryDate == summary.isoDate }
        val newContent = if (existing == null || existing.content.isBlank()) {
            recapText
        } else if (existing.content.contains("Rekap Harian LifeLedger")) {
            existing.content
        } else {
            "${existing.content.trim()}\n\n---\n$recapText"
        }
        repo.saveJournalEntry(
            JournalEntryEntity(
                id = existing?.id ?: 0L,
                entryDate = summary.isoDate,
                title = existing?.title?.ifBlank { "Rekap ${summary.displayDate}" } ?: "Rekap ${summary.displayDate}",
                content = newContent,
                gratitudeNote = existing?.gratitudeNote.orEmpty(),
                moodLevel = uiState.value.life.latestMoodToday?.moodLevel ?: existing?.moodLevel,
                tags = existing?.tags?.ifBlank { "rekap,harian" } ?: "rekap,harian"
            )
        )
        WidgetUpdater.refreshAll(container.appContext)
        _toastMessage.emit("Rekap harian berhasil dimasukkan ke Jurnal ${summary.isoDate}.")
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

    fun setMinimalWidgetEnabled(enabled: Boolean) = viewModelScope.launch {
        prefsStore.setMinimalWidgetEnabled(enabled)
        WidgetUpdater.refreshAll(container.appContext)
        _toastMessage.emit(
            if (enabled) "Widget Minimalis 1 Baris diaktifkan."
            else "Widget Minimalis 1 Baris dinonaktifkan."
        )
    }

    fun setWishlistCalcEnabled(enabled: Boolean) = viewModelScope.launch {
        prefsStore.setWishlistCalcEnabled(enabled)
        _toastMessage.emit(
            if (enabled) "Kalkulator Target Beli Barang diaktifkan."
            else "Kalkulator Target Beli Barang dinonaktifkan."
        )
    }

    fun setBackupShareSheetEnabled(enabled: Boolean) = viewModelScope.launch {
        prefsStore.setBackupShareSheetEnabled(enabled)
        _toastMessage.emit(
            if (enabled) "Tombol Kirim Backup JSON diaktifkan."
            else "Tombol Kirim Backup JSON dinonaktifkan."
        )
    }

    fun setNotifAutoDetectEnabled(enabled: Boolean) = viewModelScope.launch {
        prefsStore.setNotifAutoDetectEnabled(enabled)
        _toastMessage.emit(
            if (enabled) "Deteksi transaksi notifikasi diaktifkan. Pastikan akses notifikasi sudah diberikan."
            else "Deteksi transaksi notifikasi dinonaktifkan."
        )
    }

    fun setNotifAllowedPackagesCsv(csv: String) = viewModelScope.launch {
        prefsStore.setNotifAllowedPackagesCsv(csv)
    }

    fun dismissNotificationDraft(id: Long) = viewModelScope.launch {
        repo.updateDraftStatus(id, "DISMISSED")
        _toastMessage.emit("Draf transaksi diabaikan.")
    }

    fun markNotificationDraftSaved(id: Long) = viewModelScope.launch {
        repo.updateDraftStatus(id, "SAVED")
    }

    fun executePulsaRebalance(
        sourceBusinessAccountId: Long,
        investAccountId: Long?,
        personalAccountId: Long?,
        totalProfit: Long,
        reinvestPct: Int,
        saveInvestPct: Int,
        privePct: Int
    ) = viewModelScope.launch {
        val reinvestAmt = ((totalProfit * reinvestPct) / 100.0).roundToLong()
        val investAmt = ((totalProfit * saveInvestPct) / 100.0).roundToLong()
        val priveAmt = (totalProfit - reinvestAmt - investAmt).coerceAtLeast(0L)
        val now = System.currentTimeMillis()
        var created = 0

        if (investAmt > 0L && investAccountId != null && investAccountId != sourceBusinessAccountId) {
            repo.saveTransaction(
                TransactionEntity(
                    type = TransactionType.TRANSFER,
                    transferLabel = TransferLabel.NORMAL,
                    amount = investAmt,
                    accountId = sourceBusinessAccountId,
                    toAccountId = investAccountId,
                    title = "Rebalance Laba Pulsa → Investasi ($saveInvestPct%)",
                    note = "Bagi untung otomatis dari laba ${formatRupiah(totalProfit)}",
                    occurredAt = now
                )
            )
            created++
        }
        if (priveAmt > 0L && personalAccountId != null && personalAccountId != sourceBusinessAccountId) {
            repo.saveTransaction(
                TransactionEntity(
                    type = TransactionType.TRANSFER,
                    transferLabel = TransferLabel.TARIK_UNTUNG,
                    amount = priveAmt,
                    accountId = sourceBusinessAccountId,
                    toAccountId = personalAccountId,
                    title = "Rebalance Laba Pulsa → Prive ($privePct%)",
                    note = "Bagi untung otomatis dari laba ${formatRupiah(totalProfit)}",
                    occurredAt = now
                )
            )
            created++
        }
        WidgetUpdater.refreshAll(container.appContext)
        _toastMessage.emit("Bagi untung selesai ($created transfer dibuat; ${formatRupiah(reinvestAmt)} tetap di modal bisnis).")
    }

    fun markDayAsVacationLeave(isoDate: String, reason: String) = viewModelScope.launch {
        repo.setDateVacationFreezeForAllHabits(isoDate, reason)
            .onSuccess { message ->
                WidgetUpdater.refreshAll(container.appContext)
                _toastMessage.emit(message)
            }
            .onFailure { err ->
                _toastMessage.emit(err.message ?: "Tidak dapat memperbarui status Libur/Sakit/Cuti.")
            }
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
        prefsStore.clearModuleLocks()
        _toastMessage.emit("PIN dan kunci aplikasi/modul dinonaktifkan.")
    }

    fun setAutoBackupMode(mode: String) = viewModelScope.launch {
        prefsStore.setAutoBackupMode(mode)
        AutoBackupScheduler.applySchedule(container.appContext, mode)
        val msg = when (mode) {
            "DAILY" -> "Auto-backup harian (22:00) diaktifkan."
            "WEEKLY" -> "Auto-backup mingguan (Minggu 22:00) diaktifkan."
            else -> "Auto-backup terjadwal dinonaktifkan."
        }
        _toastMessage.emit(msg)
    }

    fun setGoalsBudgetEnabled(enabled: Boolean) = viewModelScope.launch {
        prefsStore.setGoalsBudgetEnabled(enabled)
        _toastMessage.emit(if (enabled) "Modul Tabungan & Anggaran diaktifkan." else "Modul Tabungan & Anggaran disembunyikan.")
    }

    fun setRecurringBillsEnabled(enabled: Boolean) = viewModelScope.launch {
        prefsStore.setRecurringBillsEnabled(enabled)
        RecurringBillReminderScheduler.applySchedule(container.appContext, enabled)
        _toastMessage.emit(if (enabled) "Pengingat Tagihan Rutin diaktifkan." else "Pengingat Tagihan Rutin dinonaktifkan.")
    }

    fun setLockInvestments(enabled: Boolean) = viewModelScope.launch {
        if (enabled && uiState.value.prefs.pinHash.isBlank()) {
            _toastMessage.emit("Atur PIN 6 digit terlebih dahulu.")
            return@launch
        }
        prefsStore.setLockInvestments(enabled)
    }

    fun setLockDebts(enabled: Boolean) = viewModelScope.launch {
        if (enabled && uiState.value.prefs.pinHash.isBlank()) {
            _toastMessage.emit("Atur PIN 6 digit terlebih dahulu.")
            return@launch
        }
        prefsStore.setLockDebts(enabled)
    }

    fun setLockJournal(enabled: Boolean) = viewModelScope.launch {
        if (enabled && uiState.value.prefs.pinHash.isBlank()) {
            _toastMessage.emit("Atur PIN 6 digit terlebih dahulu.")
            return@launch
        }
        prefsStore.setLockJournal(enabled)
    }

    // --- Reports Export (CSV / PDF) ---
    fun exportMonthlyReportCsv(report: MonthlyReportData) = viewModelScope.launch {
        MonthlyReportExporter.exportCsv(container.appContext, report)
            .onSuccess { path -> _toastMessage.emit("Laporan CSV tersimpan di $path") }
            .onFailure { _toastMessage.emit("Gagal export CSV: ${it.localizedMessage ?: "error"}") }
    }

    fun exportMonthlyReportPdf(report: MonthlyReportData) = viewModelScope.launch {
        MonthlyReportExporter.exportPdf(container.appContext, report)
            .onSuccess { path -> _toastMessage.emit("Laporan PDF tersimpan di $path") }
            .onFailure { _toastMessage.emit("Gagal export PDF: ${it.localizedMessage ?: "error"}") }
    }

    // --- Journal Export / Import ---
    fun exportJournals(entries: List<JournalEntryEntity>, labelSlug: String, asMarkdown: Boolean) = viewModelScope.launch {
        if (entries.isEmpty()) {
            _toastMessage.emit("Tidak ada catatan jurnal untuk diekspor.")
            return@launch
        }
        JournalTextExporter.export(container.appContext, entries, labelSlug, asMarkdown)
            .onSuccess { path -> _toastMessage.emit("Jurnal tersimpan di $path") }
            .onFailure { _toastMessage.emit("Gagal export jurnal: ${it.localizedMessage ?: "error"}") }
    }

    fun importJournals(uri: Uri) = viewModelScope.launch {
        JournalTextExporter.importFromUri(container.appContext, uri)
            .onSuccess { list ->
                if (list.isEmpty()) {
                    _toastMessage.emit("Tidak ditemukan entri jurnal yang valid di file.")
                } else {
                    repo.importJournalEntries(list)
                    _toastMessage.emit("${list.size} catatan jurnal berhasil diimpor.")
                }
            }
            .onFailure { _toastMessage.emit("Gagal import jurnal: ${it.localizedMessage ?: "format tidak didukung"}") }
    }

    // --- Customer Quick Notes ---
    fun saveCustomerNote(displayName: String, phoneNumber: String, note: String) = viewModelScope.launch {
        repo.saveCustomerNote(displayName, phoneNumber, note)
        _toastMessage.emit(if (note.isBlank()) "Catatan pelanggan dihapus." else "Catatan pelanggan tersimpan.")
    }

    // --- Saving Goals ---
    fun saveSavingGoal(goal: SavingGoalEntity) = viewModelScope.launch {
        repo.saveSavingGoal(goal)
        _toastMessage.emit(if (goal.id == 0L) "Target tabungan ditambahkan." else "Target tabungan diperbarui.")
    }

    fun deleteSavingGoal(id: Long) = viewModelScope.launch {
        repo.deleteSavingGoal(id)
        _toastMessage.emit("Target tabungan dihapus.")
    }

    // --- Category Budgets ---
    fun saveCategoryBudget(categoryId: Long, monthKey: String, limitAmount: Long) = viewModelScope.launch {
        repo.saveCategoryBudget(categoryId, monthKey, limitAmount)
        _toastMessage.emit("Batas anggaran kategori tersimpan.")
    }

    fun deleteCategoryBudget(id: Long) = viewModelScope.launch {
        repo.deleteCategoryBudget(id)
    }

    // --- Recurring Bills ---
    fun saveRecurringBill(bill: RecurringBillEntity) = viewModelScope.launch {
        repo.saveRecurringBill(bill)
        _toastMessage.emit(if (bill.id == 0L) "Tagihan rutin ditambahkan." else "Tagihan rutin diperbarui.")
    }

    fun markRecurringBillPaid(id: Long, monthKey: String = todayIsoDate().take(7)) = viewModelScope.launch {
        repo.markRecurringBillPaid(id, monthKey)
        _toastMessage.emit("Tagihan ditandai lunas untuk bulan ini.")
    }

    fun deleteRecurringBill(id: Long) = viewModelScope.launch {
        repo.deleteRecurringBill(id)
        _toastMessage.emit("Tagihan rutin dihapus.")
    }

    fun showInfoToast(message: String) = viewModelScope.launch {
        _toastMessage.emit(message)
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

    fun shareBackupJson(context: Context) = viewModelScope.launch {
        runCatching {
            val (json, summary) = container.backupManager.buildBackupJson()
            val shareDir = File(context.cacheDir, "shared_backups").apply { mkdirs() }
            // Keep cache tidy by removing older shared backups
            shareDir.listFiles()?.forEach { it.delete() }
            val fileName = "lifeledger_backup_${todayIsoDate()}.json"
            val outFile = File(shareDir, fileName)
            withContext(Dispatchers.IO) {
                outFile.writeText(json, Charsets.UTF_8)
            }
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                outFile
            )
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/json"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Backup LifeLedger (${todayIsoDate()})")
                putExtra(Intent.EXTRA_TEXT, "File backup LifeLedger (${summary.totalRecords} data).")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(sendIntent, "Kirim Backup JSON ke...").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            prefsStore.setLastBackupAt(System.currentTimeMillis())
            summary
        }.onSuccess { summary ->
            _toastMessage.emit("Membuka menu bagikan untuk ${summary.totalRecords} data backup.")
        }.onFailure {
            _toastMessage.emit("Gagal menyiapkan backup share: ${it.localizedMessage ?: "kesalahan"}")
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

    fun reconcileAccountBalance(
        account: AccountEntity,
        currentBalance: Long,
        actualBalance: Long
    ) = viewModelScope.launch {
        val diff = actualBalance - currentBalance
        if (diff == 0L) {
            _toastMessage.emit("Saldo ${account.name} sudah cocok!")
            return@launch
        }
        val txType = if (diff > 0L) TransactionType.PEMASUKAN else TransactionType.PENGELUARAN
        val absDiff = kotlin.math.abs(diff)
        repo.saveTransaction(
            TransactionEntity(
                type = txType,
                amount = absDiff,
                accountId = account.id,
                title = "Penyesuaian Saldo",
                note = "Rekonsiliasi ${account.name}: ${formatRupiah(currentBalance)} → ${formatRupiah(actualBalance)}",
                occurredAt = System.currentTimeMillis()
            )
        )
        WidgetUpdater.refreshAll(container.appContext)
        val signText = if (diff > 0L) "+${formatRupiah(absDiff)}" else "-${formatRupiah(absDiff)}"
        _toastMessage.emit("Saldo ${account.name} disesuaikan ($signText).")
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
        adminFeeRate: Double = 0.0,
        receiptPath: String = ""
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
                adminFeeRate = if (type == TransactionType.TRANSFER && adminFeeType == "PERCENT") adminFeeRate else 0.0,
                receiptPath = receiptPath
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

    // --- Preset Transfer ---
    fun saveTransferPreset(preset: TransferPresetEntity) = viewModelScope.launch {
        repo.saveTransferPreset(preset)
        _toastMessage.emit(
            if (preset.id == 0L) "Preset transfer ditambahkan."
            else "Preset transfer diperbarui."
        )
    }

    fun deleteTransferPreset(id: Long) = viewModelScope.launch {
        repo.deleteTransferPreset(id)
        _toastMessage.emit("Preset transfer dihapus.")
    }

    // --- Gamifikasi Offline ---
    fun openDailyChest() = viewModelScope.launch {
        val result = repo.openDailyChestDetailed()
        _chestClaimResult.value = result
        val msg = when {
            result.alreadyOpened -> "Peti Harian hari ini sudah dibuka."
            result.gotFreeFreeze -> "Peti dibuka! +${result.comboXp} XP Combo, +${result.coins} Koin & +1 Bonus Streak Freeze!"
            else -> "Peti dibuka! +${result.comboXp} XP Combo & +${result.coins} Koin!"
        }
        _toastMessage.emit(msg)
        if (!result.alreadyOpened) {
            forceSyncSocialStats()
        }
    }

    fun dismissChestClaimDialog() {
        _chestClaimResult.value = null
    }

    fun buyStreakFreeze() = viewModelScope.launch {
        repo.buyStreakFreeze()
            .onSuccess { _toastMessage.emit(it) }
            .onFailure { _toastMessage.emit(it.message ?: "Gagal membeli Streak Freeze.") }
    }

    // --- Developer Debug Menu (strictly gated) ---
    fun isDeveloperDebugAllowed(): Boolean {
        if (BuildConfig.DEBUG) return true
        val devEmail = "sayidiahmad5@gmail.com"
        if (_socialState.value.email.equals(devEmail, ignoreCase = true)) return true
        return runCatching {
            Firebase.auth.currentUser?.email.equals(devEmail, ignoreCase = true)
        }.getOrDefault(false)
    }

    fun debugAddXp(amount: Long = 100L) = viewModelScope.launch {
        if (!isDeveloperDebugAllowed()) {
            _toastMessage.emit("Akses debug ditolak.")
            return@launch
        }
        repo.debugAddXp(amount)
        forceSyncSocialStats()
        _toastMessage.emit("[Debug] +$amount XP ditambahkan.")
    }

    fun debugAddCoins(amount: Long = 100L) = viewModelScope.launch {
        if (!isDeveloperDebugAllowed()) {
            _toastMessage.emit("Akses debug ditolak.")
            return@launch
        }
        repo.debugAddCoins(amount)
        _toastMessage.emit("[Debug] +$amount Koin ditambahkan.")
    }

    // --- In-App Auto Update Checker (GitHub Releases + Firestore fallback) ---
    fun checkForAppUpdate(manual: Boolean = false) = viewModelScope.launch {
        container.appUpdateChecker.checkForUpdate()
            .onSuccess { updateInfo ->
                if (updateInfo != null) {
                    _availableUpdate.value = updateInfo
                } else if (manual) {
                    _toastMessage.emit("Kamu sudah menggunakan versi terbaru (v${BuildConfig.VERSION_NAME}).")
                }
            }
            .onFailure { err ->
                if (manual) {
                    val msg = if (err is FirebaseFirestoreException) friendlyFirestoreMessage(err)
                    else err.message?.takeIf { it.isNotBlank() } ?: "Koneksi bermasalah"
                    _toastMessage.emit("Gagal memeriksa update: $msg")
                }
            }
    }

    fun dismissUpdateDialog() {
        if (_availableUpdate.value?.isForceUpdate != true) {
            _availableUpdate.value = null
        }
    }

    fun debugAddStreakFreeze() = viewModelScope.launch {
        if (!isDeveloperDebugAllowed()) {
            _toastMessage.emit("Akses debug ditolak.")
            return@launch
        }
        val before = uiState.value.gamification.profile.streakFreezes
        repo.debugAddStreakFreeze()
        val after = (before + 1).coerceAtMost(GamificationEngine.MAX_STREAK_FREEZES)
        _toastMessage.emit(
            if (before >= GamificationEngine.MAX_STREAK_FREEZES) "[Debug] Stok Streak Freeze sudah penuh (3/3)."
            else "[Debug] +1 Streak Freeze ditambahkan ($after/3)."
        )
    }

    fun debugResetDailyMissions() = viewModelScope.launch {
        if (!isDeveloperDebugAllowed()) {
            _toastMessage.emit("Akses debug ditolak.")
            return@launch
        }
        repo.debugResetDailyMissions()
        forceSyncSocialStats()
        _toastMessage.emit("[Debug] Event & peti misi harian hari ini di-reset.")
    }

    fun debugSimulateMissedDay() = viewModelScope.launch {
        if (!isDeveloperDebugAllowed()) {
            _toastMessage.emit("Akses debug ditolak.")
            return@launch
        }
        val msg = repo.debugSimulateMissedDay()
        forceSyncSocialStats()
        _toastMessage.emit("[Debug] $msg")
    }

    fun purchaseOrEquipReward(item: RewardShopItem) = viewModelScope.launch {
        when (item.category) {
            "CONSUMABLE" -> buyStreakFreeze()
            "THEME" -> {
                repo.unlockOrEquipCosmetic(item.id, item.costCoins, isFrame = false)
                    .onSuccess { msg ->
                        item.accentPalette?.let { prefsStore.setAccentPalette(it) }
                        _toastMessage.emit(if (item.accentPalette != null) "Tema ${item.accentPalette.label} aktif!" else msg)
                    }
                    .onFailure { _toastMessage.emit(it.message ?: "Koin belum cukup.") }
            }
            "FRAME" -> {
                repo.unlockOrEquipCosmetic(item.id, item.costCoins, isFrame = true)
                    .onSuccess { _toastMessage.emit(it) }
                    .onFailure { _toastMessage.emit(it.message ?: "Koin belum cukup.") }
            }
        }
    }

    fun dismissFreezeBanner() = viewModelScope.launch {
        repo.dismissFreezeBanner()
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
        accountId: Long?,
        buyerName: String = "",
        paymentStatus: String = "LUNAS",
        receiveAccountId: Long? = null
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
                source = PulsaSource.MANUAL,
                buyerName = buyerName.trim(),
                paymentStatus = paymentStatus,
                receiveAccountId = if (paymentStatus.equals("KASBON", ignoreCase = true)) null else receiveAccountId
            )
        )
        WidgetUpdater.refreshAll(container.appContext)
        _toastMessage.emit(
            if (paymentStatus.equals("KASBON", ignoreCase = true) && status.equals("Sukses", ignoreCase = true)) {
                "Transaksi pulsa tersimpan & masuk Piutang (Kasbon)."
            } else {
                "Transaksi pulsa tersimpan & saldo tersinkron."
            }
        )
    }

    fun updatePulsaDetail(updated: PulsaTransactionEntity, refundAccountId: Long?) = viewModelScope.launch {
        val msg = repo.updatePulsaDetail(updated, refundAccountId)
        WidgetUpdater.refreshAll(container.appContext)
        _toastMessage.emit(msg)
    }

    fun deletePulsa(id: Long) = viewModelScope.launch {
        repo.deletePulsaTransaction(id)
        WidgetUpdater.refreshAll(container.appContext)
        _toastMessage.emit("Transaksi pulsa dihapus & saldo disesuaikan.")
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

    // --- Mood (Check-in tiap 4 jam) ---
    fun addMood(level: Int, tags: String, note: String) = viewModelScope.launch {
        val (_, label) = moodEmojiAndLabel(level)
        val slotName = com.example.ui.activity.MoodVisualPalette.slotLabel(
            com.example.ui.activity.MoodVisualPalette.slotIndexForTime(System.currentTimeMillis())
        )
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
            if (wasUpdated) "Mood slot $slotName diperbarui."
            else "Mood slot $slotName dicatat."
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
        if (isoDate != todayIsoDate()) {
            _toastMessage.emit("Riwayat terkunci — hanya hari ini yang dapat diubah.")
            return@launch
        }
        val habit = uiState.value.life.habits.firstOrNull { it.id == habitId }
        val (progress, reached) = repo.incrementHabitProgress(habitId, isoDate)
        WidgetUpdater.refreshAll(container.appContext)
        if (habit != null && habit.targetPeriod == "DAILY" && progress == habit.targetCount.coerceAtLeast(1) && reached) {
            _toastMessage.emit("Target ${habit.name} tercapai! Streak aman! 🔥")
        }
    }

    fun toggleHabitForDate(habitId: Long, isoDate: String = todayIsoDate()) = viewModelScope.launch {
        val changed = repo.toggleHabitForDate(habitId, isoDate)
        if (!changed && isoDate != todayIsoDate()) {
            _toastMessage.emit("Riwayat terkunci — hanya hari ini yang dapat diubah.")
            return@launch
        }
        WidgetUpdater.refreshAll(container.appContext)
    }

    fun toggleHabitToday(habitId: Long) = toggleHabitForDate(habitId, todayIsoDate())

    fun toggleFreezeForDate(habitId: Long, isoDate: String) = viewModelScope.launch {
        if (isoDate != todayIsoDate()) {
            _toastMessage.emit("Riwayat terkunci — Freeze hanya bisa dipakai untuk hari ini.")
            return@launch
        }
        val wasFrozen = uiState.value.life.habitLogs.any { it.habitId == habitId && it.logDate == isoDate && it.isFrozen }
        val stockBefore = uiState.value.gamification.profile.streakFreezes
        val changed = repo.toggleFreezeForDate(habitId, isoDate)
        if (changed) {
            WidgetUpdater.refreshAll(container.appContext)
            _toastMessage.emit(
                if (wasFrozen) "Freeze dibatalkan & stok dikembalikan (+1 Freeze)."
                else "Streak Freeze digunakan untuk $isoDate (-1 stok)."
            )
        } else {
            _toastMessage.emit(
                if (stockBefore <= 0) "Stok Freeze habis (0/3). Beli di Toko Reward dengan Koin."
                else "Tidak perlu Freeze — kebiasaan pada $isoDate sudah selesai."
            )
        }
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

    // --- Aksesibilitas Pengguna Baru & Modul Opsional ---
    fun setModulePulsaEnabled(enabled: Boolean) = viewModelScope.launch {
        prefsStore.setModulePulsaEnabled(enabled)
        _toastMessage.emit(
            if (enabled) "Modul Bisnis Pulsa diaktifkan."
            else "Modul Bisnis Pulsa disembunyikan (data tetap aman)."
        )
    }

    fun setModuleInvestmentsEnabled(enabled: Boolean) = viewModelScope.launch {
        prefsStore.setModuleInvestmentsEnabled(enabled)
        _toastMessage.emit(
            if (enabled) "Modul Investasi diaktifkan."
            else "Modul Investasi disembunyikan (data tetap aman)."
        )
    }

    fun setModuleSocialEnabled(enabled: Boolean) = viewModelScope.launch {
        prefsStore.setModuleSocialEnabled(enabled)
        _toastMessage.emit(
            if (enabled) "Modul Sosial & Momen diaktifkan."
            else "Modul Sosial & Momen disembunyikan (tetap bisa diakses dari Pengaturan)."
        )
    }

    fun markHomeCoachMarksSeen() = viewModelScope.launch {
        prefsStore.setHomeCoachMarksSeen(true)
    }

    fun startDemoMode() = viewModelScope.launch {
        container.seeder.seedDemoData()
        container.repository.ensureDefaultTransferPresets()
        container.repository.ensureGamificationProfileAndStreak()
        prefsStore.setOnboardingCompleted(
            pulsaEnabled = true,
            investmentsEnabled = true,
            socialEnabled = true,
            isDemoMode = true
        )
        WidgetUpdater.refreshAll(container.appContext)
        _toastMessage.emit("Mode Demo aktif — jelajahi semua fitur!")
    }

    fun completeOnboarding(
        pulsaEnabled: Boolean,
        investmentsEnabled: Boolean,
        socialEnabled: Boolean,
        loadEmptyCategories: Boolean
    ) = viewModelScope.launch {
        container.seeder.seedDefaultCategoriesOnly()
        container.repository.ensureDefaultTransferPresets()
        container.repository.ensureGamificationProfileAndStreak()
        prefsStore.setOnboardingCompleted(
            pulsaEnabled = pulsaEnabled,
            investmentsEnabled = investmentsEnabled,
            socialEnabled = socialEnabled,
            isDemoMode = false
        )
        if (loadEmptyCategories) {
            val cats = repo.loadEmptyStarterCategoriesOnly()
            if (cats > 0) {
                _toastMessage.emit("Siap digunakan! $cats kategori kosong awal ditambahkan.")
            } else {
                _toastMessage.emit("Akun bersih siap digunakan. Selamat datang di LifeLedger!")
            }
        } else {
            _toastMessage.emit("Akun bersih siap digunakan. Selamat datang di LifeLedger!")
        }
        WidgetUpdater.refreshAll(container.appContext)
    }

    fun exitDemoModeAndStartFresh() = viewModelScope.launch {
        uiState.value.life.habits.forEach { habit ->
            HabitAlarmScheduler.cancelHabitAlarm(container.appContext, habit.id)
        }
        uiState.value.life.schedules.forEach { schedule ->
            ScheduleReminderScheduler.cancelReminder(container.appContext, schedule.id)
        }
        repo.wipeAllUserData()
        prefsStore.setFreshStartCompleted(false)
        prefsStore.setSessionFlags(hasCompletedOnboarding = false, isDemoMode = false)
        detachFriendsListener()
        lastSyncedStatsSignature = ""
        _socialState.value = SocialUiState()
        withContext(NonCancellable) {
            runCatching { Firebase.auth.signOut() }
        }
        WidgetUpdater.refreshAll(container.appContext)
        _toastMessage.emit("Mode Demo diakhiri. Masuk dengan akun Google untuk mulai bersih.")
    }

    fun setPaydayCycleStartDay(day: Int) = viewModelScope.launch {
        val safe = day.coerceIn(1, 28)
        prefsStore.setPaydayCycleStartDay(safe)
        WidgetUpdater.refreshAll(container.appContext)
        _toastMessage.emit(
            if (safe == 1) "Siklus bulanan dikembalikan ke tanggal 1."
            else "Siklus bulanan dimulai setiap tanggal $safe."
        )
    }

    fun setNightTxReminder(enabled: Boolean, timeHm: String? = null) = viewModelScope.launch {
        val targetTime = timeHm ?: uiState.value.prefs.nightTxReminderTime
        prefsStore.setNightTxReminder(enabled, targetTime)
        com.example.worker.SmartNightTxReminderScheduler.applySchedule(
            container.appContext,
            enabled,
            targetTime
        )
        _toastMessage.emit(
            if (enabled) "Pengingat pintar malam aktif pukul $targetTime."
            else "Pengingat pintar malam dinonaktifkan."
        )
    }

    fun loadQuickStarterTemplates() = viewModelScope.launch {
        val (cats, habits) = repo.loadQuickStarterTemplates()
        if (cats == 0 && habits == 0) {
            _toastMessage.emit("Semua template kategori & kebiasaan awal sudah tersedia.")
        } else {
            WidgetUpdater.refreshAll(container.appContext)
            _toastMessage.emit("Template dimuat: +$cats kategori, +$habits kebiasaan.")
        }
    }

    fun performFreshStart() = viewModelScope.launch {
        uiState.value.life.habits.forEach { habit ->
            HabitAlarmScheduler.cancelHabitAlarm(container.appContext, habit.id)
        }
        prefsStore.setFreshStartCompleted(true)
        repo.wipeAllUserData()
        WidgetUpdater.refreshAll(container.appContext)
        _toastMessage.emit("Semua data berhasil dihapus. LifeLedger siap dimulai dari nol.")
    }

    fun markTooltipSeen(tabKey: String) = viewModelScope.launch {
        prefsStore.markTooltipSeen(tabKey)
    }

    // --- Hybrid Social & Leaderboard (Non-financial only) ---
    init {
        try {
            val fbAuth = Firebase.auth
            activeAuth = fbAuth
            val listener = FirebaseAuth.AuthStateListener { auth ->
                val user = auth.currentUser
                if (user == null) {
                    detachFriendsListener()
                    lastSyncedStatsSignature = ""
                    _socialState.value = SocialUiState()
                } else {
                    val prevUid = _socialState.value.uid
                    _socialState.update {
                        it.copy(
                            isSignedIn = true,
                            uid = user.uid,
                            email = user.email.orEmpty(),
                            displayName = it.displayName.ifBlank { user.displayName.orEmpty() },
                            errorMessage = null
                        )
                    }
                    if (prevUid != user.uid) {
                        attachFriendsListener(user.uid)
                        syncSocialProfileAndStats()
                    }
                }
            }
            authStateListener = listener
            fbAuth.addAuthStateListener(listener)
        } catch (_: Exception) {
            // Safe fallback when Firebase isn't initialized in JVM unit tests
        }

        // Silent in-app update check on app launch (reads public app_config/latest)
        checkForAppUpdate(manual = false)

        // Auto-sync XP/level/streak to Firestore ONLY when signed in & friendCode exists
        viewModelScope.launch {
            gamificationFlow
                .distinctUntilChanged()
                .collect { snap ->
                    val social = _socialState.value
                    if (!social.isSignedIn || social.friendCode.isBlank()) return@collect
                    val level = GamificationEngine.computeLevelProgress(snap.profile.totalXp).level
                    val weeklyXp = GamificationEngine.computePersonalBest(snap.profile, snap.events).xpThisWeek
                    val sig = "${social.uid}|$level|${snap.profile.totalXp}|$weeklyXp|${snap.profile.currentAppStreak}"
                    if (sig == lastSyncedStatsSignature) return@collect
                    lastSyncedStatsSignature = sig
                    val res = socialRepo.syncStats(
                        friendCode = social.friendCode,
                        displayName = social.displayName,
                        level = level,
                        totalXp = snap.profile.totalXp,
                        weeklyXp = weeklyXp,
                        currentStreak = snap.profile.currentAppStreak
                    )
                    res.onSuccess {
                        _socialState.update {
                            it.copy(lastSyncedAtMillis = System.currentTimeMillis(), errorMessage = null)
                        }
                    }.onFailure { err ->
                        _socialState.update {
                            it.copy(errorMessage = friendlyFirestoreMessage(err))
                        }
                    }
                }
        }
    }

    override fun onCleared() {
        detachFriendsListener()
        authStateListener?.let { listener ->
            try {
                activeAuth?.removeAuthStateListener(listener)
            } catch (_: Exception) { }
        }
        super.onCleared()
    }

    private fun detachFriendsListener() {
        friendsObserveJob?.cancel()
        friendsObserveJob = null
        friendRequestsObserveJob?.cancel()
        friendRequestsObserveJob = null
        splitBillsObserveJob?.cancel()
        splitBillsObserveJob = null
        dailyMomentsObserveJob?.cancel()
        dailyMomentsObserveJob = null
        friendTransfersObserveJob?.cancel()
        friendTransfersObserveJob = null
        chatSummariesObserveJob?.cancel()
        chatSummariesObserveJob = null
        chatMessagesObserveJob?.cancel()
        chatMessagesObserveJob = null
        chatReadObserveJob?.cancel()
        chatReadObserveJob = null
        seenIncomingRequestIds.clear()
        hasLoadedInitialRequests = false
        lastChatSummaryTimestamps.clear()
        hasLoadedInitialChatSummaries = false
        _splitBills.value = emptyList()
        _chatSummaries.value = emptyList()
        _dailyMoments.value = emptyList()
        _pendingChatUploads.value = emptyList()
        _activeChatMessages.value = emptyList()
        _activeChatFriend.value = null
        _friendLastReadAtMillis.value = null
        _chatError.value = null
    }

    private fun attachFriendsListener(uid: String) {
        detachFriendsListener()
        if (uid.isBlank()) return
        friendsObserveJob = viewModelScope.launch {
            socialRepo.observeFriends(uid)
                .retryWhen { error, attempt ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) return@retryWhen false
                    if (fsError?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED && attempt >= 2L) {
                        return@retryWhen false
                    }
                    _socialState.update {
                        it.copy(errorMessage = friendlyFirestoreMessage(fsError ?: error))
                    }
                    val backoffMs = ((attempt + 1L) * 2_000L).coerceAtMost(15_000L)
                    delay(backoffMs)
                    true
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    _socialState.update {
                        it.copy(errorMessage = friendlyFirestoreMessage(fsError ?: error))
                    }
                }
                .collect { friends ->
                    _socialState.update {
                        it.copy(
                            friends = friends,
                            errorMessage = null
                        )
                    }
                    // Hydrate active chat header if opened directly from notification before friends loaded
                    val active = _activeChatFriend.value
                    if (active != null) {
                        friends.firstOrNull { it.friendUid == active.friendUid }?.let { fresh ->
                            if (fresh != active) _activeChatFriend.value = fresh
                        }
                    }
                }
        }
        friendRequestsObserveJob = viewModelScope.launch {
            socialRepo.observeFriendRequests(uid)
                .retryWhen { error, attempt ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) return@retryWhen false
                    if (fsError?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED && attempt >= 2L) {
                        return@retryWhen false
                    }
                    _socialState.update {
                        it.copy(errorMessage = friendlyFirestoreMessage(fsError ?: error))
                    }
                    val backoffMs = ((attempt + 1L) * 2_000L).coerceAtMost(15_000L)
                    delay(backoffMs)
                    true
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    _socialState.update {
                        it.copy(errorMessage = friendlyFirestoreMessage(fsError ?: error))
                    }
                }
                .collect { requests ->
                    val incoming = requests.filter {
                        it.toUid == uid && it.status == SocialConstants.REQ_PENDING
                    }
                    val sent = requests.filter {
                        it.fromUid == uid && it.status == SocialConstants.REQ_PENDING
                    }
                    val accepted = requests.filter {
                        it.status == SocialConstants.REQ_ACCEPTED &&
                            (it.fromUid == uid || it.toUid == uid)
                    }
                    val acceptedUids = accepted
                        .mapNotNull { req ->
                            when {
                                req.fromUid == uid -> req.toUid
                                req.toUid == uid -> req.fromUid
                                else -> null
                            }
                        }
                        .toSet()

                    if (!hasLoadedInitialRequests) {
                        seenIncomingRequestIds.addAll(incoming.map { it.requestId })
                        hasLoadedInitialRequests = true
                    } else {
                        incoming.forEach { req ->
                            if (seenIncomingRequestIds.add(req.requestId)) {
                                SocialNotificationHelper.showFriendRequestNotification(
                                    context = container.appContext,
                                    requestId = req.requestId,
                                    senderName = req.fromName.ifBlank { req.fromFriendCode },
                                    bodyText = "${req.fromName.ifBlank { req.fromFriendCode }} mengirim permintaan pertemanan."
                                )
                            }
                        }
                    }

                    _socialState.update {
                        it.copy(
                            incomingRequests = incoming,
                            sentRequests = sent,
                            acceptedRequests = accepted,
                            acceptedRequestUids = acceptedUids,
                            errorMessage = null
                        )
                    }
                }
        }
        chatSummariesObserveJob = viewModelScope.launch {
            chatSplitRepo.observeChatSummaries(uid)
                .catch { error ->
                    if (error is CancellationException) throw error
                }
                .collect { summaries ->
                    _chatSummaries.value = summaries
                    if (!hasLoadedInitialChatSummaries) {
                        summaries.forEach { lastChatSummaryTimestamps[it.chatId] = it.updatedAtMillis }
                        hasLoadedInitialChatSummaries = true
                    } else {
                        val activeFriendUid = _activeChatFriend.value?.friendUid
                        summaries.forEach { summary ->
                            val prevTs = lastChatSummaryTimestamps[summary.chatId] ?: 0L
                            lastChatSummaryTimestamps[summary.chatId] = summary.updatedAtMillis
                            val isNewIncoming = summary.updatedAtMillis > prevTs &&
                                summary.lastSenderUid.isNotBlank() &&
                                summary.lastSenderUid != uid
                            val isOpenRightNow = activeFriendUid != null && summary.lastSenderUid == activeFriendUid
                            if (isNewIncoming && !isOpenRightNow) {
                                val senderName = _socialState.value.friends
                                    .firstOrNull { it.friendUid == summary.lastSenderUid }
                                    ?.displayName
                                    ?.ifBlank { "Teman" }
                                    ?: "Teman"
                                SocialNotificationHelper.showChatNotification(
                                    context = container.appContext,
                                    friendUid = summary.lastSenderUid,
                                    senderName = senderName,
                                    messageText = summary.lastMessageText
                                )
                            }
                        }
                    }
                }
        }
        splitBillsObserveJob = viewModelScope.launch {
            chatSplitRepo.observeSplitBills(uid)
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    _socialState.update {
                        it.copy(errorMessage = friendlyFirestoreMessage(fsError ?: error))
                    }
                }
                .collect { bills ->
                    _splitBills.value = bills
                    // Auto-create local Room Piutang for bills created by current user (idempotent)
                    bills.filter { it.creatorUid == uid }.forEach { bill ->
                        bill.participantUids
                            .filter { it != uid }
                            .forEach { pUid ->
                                val status = bill.participantStatuses[pUid] ?: SocialConstants.STATUS_UNPAID
                                if (status != SocialConstants.STATUS_PAID) {
                                    val share = bill.shares[pUid] ?: 0L
                                    if (share > 0L) {
                                        repo.createSplitBillPiutangIfAbsent(
                                            billId = bill.billId,
                                            participantUid = pUid,
                                            personName = bill.participantNames[pUid] ?: "Teman",
                                            amount = share,
                                            note = "Split Bill: ${bill.title}"
                                        )
                                    }
                                }
                            }
                    }
                }
        }
        dailyMomentsObserveJob = viewModelScope.launch {
            chatSplitRepo.observeDailyMoments(uid)
                .catch { error ->
                    if (error is CancellationException) throw error
                }
                .collect { moments ->
                    _dailyMoments.value = moments
                }
        }
        friendTransfersObserveJob = viewModelScope.launch {
            chatSplitRepo.observeFriendTransfers(uid)
                .catch { error ->
                    if (error is CancellationException) throw error
                }
                .collect { transfers ->
                    val acceptedOutgoing = transfers.filter {
                        it.senderUid == uid &&
                            it.status == SocialConstants.TRANSFER_ACCEPTED &&
                            it.transferId.isNotBlank() &&
                            it.amount > 0L
                    }
                    acceptedOutgoing.forEach { transfer ->
                        val syncKey = "out_${transfer.transferId}"
                        if (markTransferRecordedIfAbsent(syncKey)) {
                            val accId = transfer.senderAccountId
                                ?.takeIf { id -> uiState.value.finance.accounts.any { it.id == id } }
                                ?: uiState.value.finance.accounts.firstOrNull()?.id
                            if (accId != null) {
                                val noteText = buildString {
                                    append("Transfer ke ${transfer.receiverName.ifBlank { "Teman" }} diterima")
                                    if (transfer.note.isNotBlank()) append(" • ${transfer.note}")
                                }
                                repo.saveTransaction(
                                    TransactionEntity(
                                        type = TransactionType.PENGELUARAN,
                                        amount = transfer.amount,
                                        accountId = accId,
                                        title = "Transfer ke ${transfer.receiverName.ifBlank { "Teman" }}",
                                        note = noteText,
                                        occurredAt = transfer.updatedAt?.toDate()?.time ?: System.currentTimeMillis()
                                    )
                                )
                                WidgetUpdater.refreshAll(container.appContext)
                                _toastMessage.emit(
                                    "Transfer ${formatRupiah(transfer.amount)} ke ${transfer.receiverName.ifBlank { "teman" }} diterima & dicatat sebagai pengeluaran."
                                )
                            } else {
                                unmarkTransferRecorded(syncKey)
                            }
                        }
                    }
                }
        }
    }

    private fun transferSyncPrefs() =
        container.appContext.getSharedPreferences("lifeledger_transfer_sync", Context.MODE_PRIVATE)

    private fun markTransferRecordedIfAbsent(key: String): Boolean {
        val prefs = transferSyncPrefs()
        val current = prefs.getStringSet("recorded_ids", emptySet()).orEmpty().toMutableSet()
        if (!current.add(key)) return false
        prefs.edit().putStringSet("recorded_ids", current).apply()
        return true
    }

    private fun unmarkTransferRecorded(key: String) {
        val prefs = transferSyncPrefs()
        val current = prefs.getStringSet("recorded_ids", emptySet()).orEmpty().toMutableSet()
        if (current.remove(key)) {
            prefs.edit().putStringSet("recorded_ids", current).apply()
        }
    }

    fun syncFcmToken() {
        if (!_socialState.value.isSignedIn) return
        try {
            FirebaseMessaging.getInstance().token
                .addOnSuccessListener { token ->
                    if (!token.isNullOrBlank()) {
                        SocialNotificationHelper.saveCachedToken(container.appContext, token)
                        viewModelScope.launch { socialRepo.saveFcmToken(token) }
                    }
                }
                .addOnFailureListener {
                    val cached = SocialNotificationHelper.getCachedToken(container.appContext)
                    if (!cached.isNullOrBlank()) {
                        viewModelScope.launch { socialRepo.saveFcmToken(cached) }
                    }
                }
        } catch (_: Exception) {
            val cached = SocialNotificationHelper.getCachedToken(container.appContext)
            if (!cached.isNullOrBlank()) {
                viewModelScope.launch { socialRepo.saveFcmToken(cached) }
            }
        }
    }

    fun onSocialAuthSucceeded() {
        val user = try {
            Firebase.auth.currentUser
        } catch (_: Exception) {
            null
        } ?: return
        _socialState.update {
            it.copy(
                isSignedIn = true,
                uid = user.uid,
                email = user.email.orEmpty(),
                displayName = user.displayName.orEmpty(),
                errorMessage = null
            )
        }
        attachFriendsListener(user.uid)
        syncSocialProfileAndStats(showToastOnSuccess = true)
        syncFcmToken()
    }

    fun onSocialSignedOut() {
        detachFriendsListener()
        lastSyncedStatsSignature = ""
        _socialState.value = SocialUiState()
        viewModelScope.launch {
            _toastMessage.emit("Berhasil keluar. Mode tamu offline tetap aktif.")
        }
    }

    fun refreshSocialData() = syncSocialProfileAndStats(showToastOnSuccess = true, refreshFriendsToo = true)

    private fun forceSyncSocialStats() {
        lastSyncedStatsSignature = ""
        if (_socialState.value.isSignedIn && _socialState.value.friendCode.isNotBlank()) {
            syncSocialProfileAndStats(showToastOnSuccess = false, refreshFriendsToo = false)
        }
    }

    private fun syncSocialProfileAndStats(
        showToastOnSuccess: Boolean = false,
        refreshFriendsToo: Boolean = true
    ) = viewModelScope.launch {
        if (!_socialState.value.isSignedIn) return@launch
        _socialState.update { it.copy(isSyncing = true, errorMessage = null) }
        val snap = uiState.value.gamification
        val level = GamificationEngine.computeLevelProgress(snap.profile.totalXp).level
        val weeklyXp = GamificationEngine.computePersonalBest(snap.profile, snap.events).xpThisWeek

        val profileResult = socialRepo.ensureUserProfileAndSync(
            level = level,
            totalXp = snap.profile.totalXp,
            weeklyXp = weeklyXp,
            currentStreak = snap.profile.currentAppStreak
        )

        profileResult.onSuccess { profile ->
            lastSyncedStatsSignature = "${profile.userId}|$level|${snap.profile.totalXp}|$weeklyXp|${snap.profile.currentAppStreak}"
            _socialState.update {
                it.copy(
                    displayName = profile.displayName,
                    friendCode = profile.friendCode,
                    email = profile.email.orEmpty(),
                    lastSyncedAtMillis = System.currentTimeMillis(),
                    errorMessage = null
                )
            }
            if (refreshFriendsToo && _socialState.value.friends.isNotEmpty()) {
                socialRepo.refreshFriends(_socialState.value.friends)
            }
            syncFcmToken()
            if (showToastOnSuccess) {
                _toastMessage.emit("Profil & XP berhasil disinkronkan (${profile.friendCode}).")
            }
        }.onFailure { err ->
            val msg = friendlyFirestoreMessage(err)
            _socialState.update { it.copy(errorMessage = msg) }
            if (showToastOnSuccess) _toastMessage.emit(msg)
        }
        _socialState.update { it.copy(isSyncing = false) }
    }

    fun addFriendByCode(rawCode: String, onSuccess: () -> Unit = {}) =
        sendFriendRequest(rawCode, onSuccess)

    fun sendFriendRequest(rawQuery: String, onSuccess: () -> Unit = {}) = viewModelScope.launch {
        val social = _socialState.value
        if (!social.isSignedIn || social.friendCode.isBlank()) {
            _toastMessage.emit("Silakan masuk dengan Google terlebih dahulu.")
            return@launch
        }
        _socialState.update { it.copy(isAddingFriend = true, errorMessage = null) }
        val result = socialRepo.sendFriendRequest(
            rawQuery = rawQuery,
            myFriendCode = social.friendCode,
            myDisplayName = social.displayName.ifBlank { "Pengguna LifeLedger" }
        )
        result.onSuccess { req ->
            onSuccess()
            _toastMessage.emit("Permintaan pertemanan dikirim ke ${req.toName} (${req.toFriendCode})!")
        }.onFailure { err ->
            val msg = err.message?.takeIf { it.isNotBlank() && err !is FirebaseFirestoreException }
                ?: friendlyFirestoreMessage(err)
            _socialState.update { it.copy(errorMessage = msg) }
            _toastMessage.emit(msg)
        }
        _socialState.update { it.copy(isAddingFriend = false) }
    }

    fun acceptFriendRequest(request: RemoteFriendRequest) = viewModelScope.launch {
        val social = _socialState.value
        if (!social.isSignedIn || social.friendCode.isBlank()) return@launch
        val snap = uiState.value.gamification
        val level = GamificationEngine.computeLevelProgress(snap.profile.totalXp).level
        val weeklyXp = GamificationEngine.computePersonalBest(snap.profile, snap.events).xpThisWeek
        socialRepo.acceptFriendRequest(
            request = request,
            myFriendCode = social.friendCode,
            myDisplayName = social.displayName.ifBlank { "Pengguna LifeLedger" },
            myLevel = level,
            myTotalXp = snap.profile.totalXp,
            myWeeklyXp = weeklyXp,
            myStreak = snap.profile.currentAppStreak
        ).onSuccess {
            _toastMessage.emit("Sekarang kamu berteman dengan ${request.fromName}! Chat & Split Bill aktif.")
        }.onFailure { err ->
            val msg = err.message?.takeIf { it.isNotBlank() && err !is FirebaseFirestoreException }
                ?: friendlyFirestoreMessage(err)
            _toastMessage.emit(msg)
        }
    }

    fun rejectFriendRequest(request: RemoteFriendRequest) = viewModelScope.launch {
        socialRepo.rejectFriendRequest(request)
            .onSuccess { _toastMessage.emit("Permintaan dari ${request.fromName} ditolak.") }
            .onFailure { _toastMessage.emit(friendlyFirestoreMessage(it)) }
    }

    fun cancelFriendRequest(request: RemoteFriendRequest) = viewModelScope.launch {
        socialRepo.cancelFriendRequest(request)
            .onSuccess { _toastMessage.emit("Permintaan ke ${request.toName} dibatalkan.") }
            .onFailure { _toastMessage.emit(friendlyFirestoreMessage(it)) }
    }

    fun removeFriend(friendUid: String) = viewModelScope.launch {
        socialRepo.removeFriend(friendUid)
            .onSuccess { _toastMessage.emit("Teman dihapus dari daftar pertemanan.") }
            .onFailure { _toastMessage.emit(friendlyFirestoreMessage(it)) }
    }

    fun updateSocialDisplayName(newName: String) = viewModelScope.launch {
        val social = _socialState.value
        if (!social.isSignedIn || social.friendCode.isBlank()) return@launch
        val snap = uiState.value.gamification
        val level = GamificationEngine.computeLevelProgress(snap.profile.totalXp).level
        val weeklyXp = GamificationEngine.computePersonalBest(snap.profile, snap.events).xpThisWeek
        socialRepo.updateDisplayName(
            friendCode = social.friendCode,
            newName = newName,
            level = level,
            totalXp = snap.profile.totalXp,
            weeklyXp = weeklyXp,
            currentStreak = snap.profile.currentAppStreak
        ).onSuccess { savedName ->
            _socialState.update { it.copy(displayName = savedName, lastSyncedAtMillis = System.currentTimeMillis()) }
            _toastMessage.emit("Nama tampilan diperbarui.")
        }.onFailure { err ->
            _toastMessage.emit(friendlyFirestoreMessage(err))
        }
    }

    // --- Real-Time Chat & Split Bill (Tahap 2) ---
    fun isFriendMutuallyAccepted(friendUid: String): Boolean =
        friendUid in _socialState.value.acceptedRequestUids

    fun openChatByFriendUid(friendUid: String, fallbackName: String = ""): Boolean {
        val social = _socialState.value
        if (!social.isSignedIn || friendUid.isBlank()) return false
        val matched = social.friends.firstOrNull { it.friendUid == friendUid }
        val target = matched ?: RemoteFriendEntry(
            friendUid = friendUid,
            displayName = fallbackName.ifBlank { "Teman" },
            status = if (friendUid in social.acceptedRequestUids) SocialConstants.REQ_ACCEPTED else SocialConstants.REQ_PENDING
        )
        return openChatWithFriend(target)
    }

    fun openChatByFriendUidDirect(friendUid: String, fallbackName: String = ""): Boolean {
        val social = _socialState.value
        val currentUid = social.uid.ifBlank {
            try { Firebase.auth.currentUser?.uid.orEmpty() } catch (_: Exception) { "" }
        }
        if (currentUid.isBlank() || friendUid.isBlank()) return false
        val matched = social.friends.firstOrNull { it.friendUid == friendUid }
        val acceptedReq = social.acceptedRequests.firstOrNull {
            it.fromUid == friendUid || it.toUid == friendUid
        }
        val target = matched ?: RemoteFriendEntry(
            friendUid = friendUid,
            friendCode = when {
                acceptedReq?.fromUid == friendUid -> acceptedReq.fromFriendCode
                acceptedReq?.toUid == friendUid -> acceptedReq.toFriendCode
                else -> ""
            },
            displayName = fallbackName.ifBlank {
                when {
                    acceptedReq?.fromUid == friendUid -> acceptedReq.fromName
                    acceptedReq?.toUid == friendUid -> acceptedReq.toName
                    else -> "Teman"
                }
            }.ifBlank { "Teman" },
            status = SocialConstants.REQ_ACCEPTED
        )
        return openChatWithFriendInternal(currentUid, target)
    }

    fun openChatWithFriend(friend: RemoteFriendEntry): Boolean {
        val currentUid = _socialState.value.uid
        if (currentUid.isBlank()) return false
        if (friend.friendUid !in _socialState.value.acceptedRequestUids) {
            viewModelScope.launch {
                _toastMessage.emit("Terima permintaan pertemanan dua arah terlebih dahulu untuk memulai chat.")
            }
            return false
        }
        return openChatWithFriendInternal(currentUid, friend)
    }

    private fun openChatWithFriendInternal(currentUid: String, friend: RemoteFriendEntry): Boolean {
        val currentUser = try {
            com.google.firebase.auth.FirebaseAuth.getInstance().currentUser
        } catch (_: Exception) {
            null
        }
        if (currentUser == null || currentUser.uid != currentUid) {
            viewModelScope.launch {
                _toastMessage.emit("Sesi login belum aktif. Silakan masuk dengan Google terlebih dahulu.")
            }
            return false
        }
        _activeChatFriend.value = friend
        _activeChatMessages.value = emptyList()
        _friendLastReadAtMillis.value = null
        _chatError.value = null
        chatMessagesObserveJob?.cancel()
        chatReadObserveJob?.cancel()
        val chatId = SocialConstants.buildChatId(currentUid, friend.friendUid)
        viewModelScope.launch { chatSplitRepo.markChatRead(chatId) }
        chatReadObserveJob = viewModelScope.launch {
            chatSplitRepo.observeChatLastReadAt(chatId, friend.friendUid)
                .collect { readAt -> _friendLastReadAtMillis.value = readAt }
        }
        chatMessagesObserveJob = viewModelScope.launch {
            chatSplitRepo.observeMessages(chatId, currentUid)
                .retryWhen { error, attempt ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) return@retryWhen false
                    if (fsError?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED && attempt < 1L) {
                        val user = try {
                            com.google.firebase.auth.FirebaseAuth.getInstance().currentUser
                        } catch (_: Exception) {
                            null
                        }
                        if (user != null) {
                            runCatching { user.getIdToken(true).await() }
                            delay(400L)
                            return@retryWhen true
                        }
                    }
                    false
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    _chatError.value = friendlyFirestoreMessage(fsError ?: error)
                }
                .collect { msgs ->
                    _chatError.value = null
                    _activeChatMessages.value = msgs
                    if (msgs.any { it.senderUid != currentUid }) {
                        chatSplitRepo.markChatRead(chatId)
                    }
                }
        }
        return true
    }

    fun clearChatError() {
        _chatError.value = null
    }

    fun closeChat() {
        chatMessagesObserveJob?.cancel()
        chatMessagesObserveJob = null
        chatReadObserveJob?.cancel()
        chatReadObserveJob = null
        _activeChatFriend.value = null
        _activeChatMessages.value = emptyList()
        _friendLastReadAtMillis.value = null
        _chatError.value = null
    }

    fun sendChatText(
        friendUid: String,
        text: String,
        replyTo: RemoteChatMessage? = null
    ) = viewModelScope.launch {
        val senderName = _socialState.value.displayName.ifBlank { "Pengguna" }
        val replySnippet = replyTo?.let { msg ->
            when (msg.messageType) {
                SocialConstants.MSG_STICKER -> {
                    if (CustomStickerStore.isCustomStickerText(msg.text)) {
                        "Stiker"
                    } else {
                        val s = com.example.data.social.ChatStickerPack.findById(msg.text)
                        if (s != null) "${s.emoji} ${s.label}" else "Stiker"
                    }
                }
                SocialConstants.MSG_IMAGE -> msg.text.ifBlank { "📷 Foto" }
                SocialConstants.MSG_VOICE -> "🎤 Voice Note"
                SocialConstants.MSG_MOOD -> "Mood: ${msg.moodLabel ?: "Harian"}"
                SocialConstants.MSG_SPLIT_BILL -> "Split Bill: ${msg.splitBillTitle ?: msg.text}"
                SocialConstants.MSG_TRANSFER -> {
                    val amt = msg.transferAmount?.let { formatRupiah(it) }.orEmpty()
                    if (amt.isNotBlank()) "Transfer $amt" else "Transfer Saldo"
                }
                SocialConstants.MSG_APP_CARD -> msg.cardTitle?.ifBlank { "Kartu Momen" } ?: "Kartu Momen"
                else -> msg.text
            }.take(160)
        }
        val replySender = replyTo?.let { msg ->
            if (msg.senderUid == _socialState.value.uid) "Kamu"
            else msg.senderName.ifBlank { "Teman" }
        }
        chatSplitRepo.sendChatMessage(
            friendUid = friendUid,
            senderName = senderName,
            messageType = SocialConstants.MSG_TEXT,
            text = text,
            replyToMessageId = replyTo?.messageId,
            replyToSenderName = replySender,
            replyToText = replySnippet,
            replyToType = replyTo?.messageType
        ).onFailure { err ->
            val msg = friendlyFirestoreMessage(err)
            // Show once via Snackbar only (avoid duplicate top banner + Snackbar)
            if (_chatError.value == null) {
                _toastMessage.emit(msg)
            } else {
                _chatError.value = msg
            }
        }
    }

    fun replyToDailyMoment(
        moment: RemoteDailyMoment,
        replyText: String
    ) = viewModelScope.launch {
        val cleanReply = replyText.trim()
        if (cleanReply.isEmpty()) return@launch
        val uid = _socialState.value.uid
        if (uid.isBlank() || moment.authorUid.isBlank() || moment.authorUid == uid) return@launch
        val senderName = _socialState.value.displayName.ifBlank { "Pengguna" }
        val statusPreview = if (moment.statusType == SocialConstants.STATUS_APP_CARD) {
            val title = moment.cardTitle?.trim().orEmpty().ifBlank { "Kartu Momen" }
            val metric = if (!moment.cardHideAmount) moment.cardMetric?.trim().orEmpty() else ""
            if (metric.isNotEmpty()) "$title • $metric" else title
        } else {
            moment.caption.trim().ifBlank { "Status Foto" }
        }.take(160)
        chatSplitRepo.sendChatMessage(
            friendUid = moment.authorUid,
            senderName = senderName,
            messageType = SocialConstants.MSG_TEXT,
            text = cleanReply,
            replyToMessageId = moment.momentId,
            replyToSenderName = moment.authorName.ifBlank { "Teman" },
            replyToText = statusPreview,
            replyToType = SocialConstants.REPLY_TYPE_STATUS
        ).onSuccess {
            _toastMessage.emit("Balasan terkirim ke ${moment.authorName.ifBlank { "teman" }}.")
        }.onFailure { err ->
            _toastMessage.emit(friendlyFirestoreMessage(err))
        }
    }

    fun shareMoodInChat(friendUid: String, level: Int, label: String, note: String) = viewModelScope.launch {
        val senderName = _socialState.value.displayName.ifBlank { "Pengguna" }
        chatSplitRepo.sendChatMessage(
            friendUid = friendUid,
            senderName = senderName,
            messageType = SocialConstants.MSG_MOOD,
            text = note,
            moodLevel = level,
            moodLabel = label
        ).onSuccess {
            _toastMessage.emit("Kartu mood terkirim ke chat.")
        }.onFailure { err ->
            val msg = friendlyFirestoreMessage(err)
            if (_chatError.value == null) {
                _toastMessage.emit(msg)
            } else {
                _chatError.value = msg
            }
        }
    }

    fun sendChatImage(friendUid: String, imageUri: android.net.Uri, caption: String = "") = viewModelScope.launch {
        val uid = _socialState.value.uid
        if (uid.isBlank()) return@launch
        val senderName = _socialState.value.displayName.ifBlank { "Pengguna" }
        val chatId = SocialConstants.buildChatId(uid, friendUid)
        val localId = "img_${System.currentTimeMillis()}"
        _pendingChatUploads.update {
            it + MediaUploadItem(
                localId = localId,
                chatId = chatId,
                messageType = SocialConstants.MSG_IMAGE,
                localPreviewUri = imageUri.toString(),
                progress = 0.08f
            )
        }
        val compressed = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            SocialMediaHelper.compressImageToJpegBytes(container.appContext, imageUri)
        }
        if (compressed == null) {
            _pendingChatUploads.update { list -> list.filterNot { it.localId == localId } }
            _toastMessage.emit("Gagal membaca atau mengompresi foto.")
            return@launch
        }
        val res = chatSplitRepo.uploadAndSendChatImage(
            friendUid = friendUid,
            senderName = senderName,
            jpegBytes = compressed,
            caption = caption,
            onProgress = { pct ->
                _pendingChatUploads.update { list ->
                    list.map { if (it.localId == localId) it.copy(progress = pct) else it }
                }
            }
        )
        _pendingChatUploads.update { list -> list.filterNot { it.localId == localId } }
        res.onFailure { err ->
            val msg = err.message?.takeIf { it.isNotBlank() && err !is FirebaseFirestoreException }
                ?: friendlyFirestoreMessage(err)
            _toastMessage.emit("Gagal mengunggah foto: $msg")
        }
    }

    fun sendChatVoiceNote(friendUid: String, audioFile: File, durationMs: Long) = viewModelScope.launch {
        val uid = _socialState.value.uid
        if (uid.isBlank()) return@launch
        val senderName = _socialState.value.displayName.ifBlank { "Pengguna" }
        val chatId = SocialConstants.buildChatId(uid, friendUid)
        val localId = "vn_${System.currentTimeMillis()}"
        _pendingChatUploads.update {
            it + MediaUploadItem(
                localId = localId,
                chatId = chatId,
                messageType = SocialConstants.MSG_VOICE,
                durationMs = durationMs,
                progress = 0.1f
            )
        }
        val res = chatSplitRepo.uploadAndSendVoiceNote(
            friendUid = friendUid,
            senderName = senderName,
            audioFile = audioFile,
            durationMs = durationMs,
            onProgress = { pct ->
                _pendingChatUploads.update { list ->
                    list.map { if (it.localId == localId) it.copy(progress = pct) else it }
                }
            }
        )
        runCatching { audioFile.delete() }
        _pendingChatUploads.update { list -> list.filterNot { it.localId == localId } }
        res.onFailure { err ->
            val msg = err.message?.takeIf { it.isNotBlank() && err !is FirebaseFirestoreException }
                ?: friendlyFirestoreMessage(err)
            _toastMessage.emit("Gagal mengirim voice note: $msg")
        }
    }

    fun toggleChatMessageReaction(
        friendUid: String,
        message: RemoteChatMessage,
        emoji: String
    ) = viewModelScope.launch {
        chatSplitRepo.toggleMessageReaction(
            friendUid = friendUid,
            messageId = message.messageId,
            currentReactions = message.reactions,
            emoji = emoji
        ).onFailure { err ->
            _toastMessage.emit(friendlyFirestoreMessage(err))
        }
    }

    fun sendChatSticker(friendUid: String, stickerId: String) = viewModelScope.launch {
        val senderName = _socialState.value.displayName.ifBlank { "Pengguna" }
        chatSplitRepo.sendChatMessage(
            friendUid = friendUid,
            senderName = senderName,
            messageType = SocialConstants.MSG_STICKER,
            text = stickerId
        ).onFailure { err ->
            val msg = friendlyFirestoreMessage(err)
            if (_chatError.value == null) {
                _toastMessage.emit(msg)
            } else {
                _chatError.value = msg
            }
        }
    }

    fun sendChatCustomSticker(friendUid: String, sticker: CustomSticker) = viewModelScope.launch {
        val senderName = _socialState.value.displayName.ifBlank { "Pengguna" }
        chatSplitRepo.sendChatMessage(
            friendUid = friendUid,
            senderName = senderName,
            messageType = SocialConstants.MSG_STICKER,
            text = CustomStickerStore.toMessageText(sticker.id),
            mediaUrl = sticker.dataUri
        ).onFailure { err ->
            val msg = friendlyFirestoreMessage(err)
            if (_chatError.value == null) {
                _toastMessage.emit(msg)
            } else {
                _chatError.value = msg
            }
        }
    }

    fun sendFriendTransfer(
        friend: RemoteFriendEntry,
        amount: Long,
        sourceAccount: AccountEntity?,
        note: String,
        onSuccess: () -> Unit = {}
    ) = viewModelScope.launch {
        val social = _socialState.value
        if (!social.isSignedIn || social.uid.isBlank()) {
            _toastMessage.emit("Silakan masuk dengan Google terlebih dahulu di tab Sosial.")
            return@launch
        }
        val senderName = social.displayName.ifBlank { "Pengguna" }
        chatSplitRepo.sendFriendTransfer(
            friendUid = friend.friendUid,
            friendName = friend.displayName.ifBlank { "Teman" },
            senderName = senderName,
            amount = amount,
            note = note,
            senderAccountId = sourceAccount?.id,
            senderAccountName = sourceAccount?.name.orEmpty()
        ).onSuccess {
            onSuccess()
            _toastMessage.emit("Transfer ${formatRupiah(amount)} dikirim. Menunggu konfirmasi ${friend.displayName.ifBlank { "teman" }}.")
        }.onFailure { err ->
            val msg = err.message?.takeIf { it.isNotBlank() && err !is FirebaseFirestoreException }
                ?: friendlyFirestoreMessage(err)
            if (_chatError.value == null) {
                _toastMessage.emit(msg)
            } else {
                _chatError.value = msg
            }
        }
    }

    fun acceptFriendTransfer(
        message: RemoteChatMessage,
        targetAccount: AccountEntity?
    ) = viewModelScope.launch {
        val social = _socialState.value
        val uid = social.uid
        if (!social.isSignedIn || uid.isBlank()) {
            _toastMessage.emit("Silakan masuk dengan Google terlebih dahulu di tab Sosial.")
            return@launch
        }
        val transferId = message.transferId.orEmpty()
        val amount = message.transferAmount ?: 0L
        if (transferId.isBlank() || amount <= 0L) {
            _toastMessage.emit("Data transfer tidak lengkap.")
            return@launch
        }
        val chatId = SocialConstants.buildChatId(uid, message.senderUid)
        chatSplitRepo.respondToFriendTransfer(
            transferId = transferId,
            chatId = chatId,
            messageId = message.messageId,
            accept = true
        ).onSuccess {
            val syncKey = "in_$transferId"
            val accId = targetAccount?.id ?: uiState.value.finance.accounts.firstOrNull()?.id
            if (accId != null && markTransferRecordedIfAbsent(syncKey)) {
                val fromName = message.senderName.ifBlank { "Teman" }
                val noteText = buildString {
                    append("Transfer diterima dari $fromName")
                    if (message.text.isNotBlank()) append(" • ${message.text}")
                }
                repo.saveTransaction(
                    TransactionEntity(
                        type = TransactionType.PEMASUKAN,
                        amount = amount,
                        accountId = accId,
                        title = "Transfer dari $fromName",
                        note = noteText,
                        occurredAt = System.currentTimeMillis()
                    )
                )
                WidgetUpdater.refreshAll(container.appContext)
            }
            _toastMessage.emit("Saldo ${formatRupiah(amount)} diterima & dicatat sebagai pemasukan!")
        }.onFailure { err ->
            val msg = friendlyFirestoreMessage(err)
            if (_chatError.value == null) {
                _toastMessage.emit(msg)
            } else {
                _chatError.value = msg
            }
        }
    }

    fun declineFriendTransfer(message: RemoteChatMessage) = viewModelScope.launch {
        val social = _socialState.value
        val uid = social.uid
        if (!social.isSignedIn || uid.isBlank()) return@launch
        val transferId = message.transferId.orEmpty()
        val chatId = SocialConstants.buildChatId(uid, message.senderUid)
        chatSplitRepo.respondToFriendTransfer(
            transferId = transferId,
            chatId = chatId,
            messageId = message.messageId,
            accept = false
        ).onSuccess {
            _toastMessage.emit("Transfer ditolak.")
        }.onFailure { err ->
            val msg = friendlyFirestoreMessage(err)
            if (_chatError.value == null) {
                _toastMessage.emit(msg)
            } else {
                _chatError.value = msg
            }
        }
    }

    fun sendChatAppCard(
        friendUid: String,
        card: com.example.data.social.ShareableAppCard,
        note: String = "",
        onSuccess: () -> Unit = {}
    ) = viewModelScope.launch {
        val social = _socialState.value
        if (!social.isSignedIn || social.uid.isBlank()) {
            _toastMessage.emit("Silakan masuk dengan Google terlebih dahulu di tab Sosial.")
            return@launch
        }
        val senderName = social.displayName.ifBlank { "Pengguna" }
        val finalMetric = if (card.hideAmount) "" else card.metricText.trim()
        chatSplitRepo.sendChatMessage(
            friendUid = friendUid,
            senderName = senderName,
            messageType = SocialConstants.MSG_APP_CARD,
            text = note.trim().take(200),
            cardCategory = card.category,
            cardTitle = card.title.trim(),
            cardSubtitle = card.subtitle.trim(),
            cardMetric = finalMetric,
            cardPayload = card.payload,
            cardHideAmount = card.hideAmount
        ).onSuccess {
            onSuccess()
            _toastMessage.emit("Kartu momen berhasil dikirim ke chat!")
        }.onFailure { err ->
            val msg = friendlyFirestoreMessage(err)
            if (_chatError.value == null) {
                _toastMessage.emit(msg)
            } else {
                _chatError.value = msg
            }
        }
    }

    fun postAppCardDailyMoment(
        card: com.example.data.social.ShareableAppCard,
        caption: String = "",
        onSuccess: () -> Unit = {}
    ) = viewModelScope.launch {
        val social = _socialState.value
        if (!social.isSignedIn || social.uid.isBlank()) {
            _toastMessage.emit("Silakan masuk dengan Google terlebih dahulu di tab Sosial.")
            return@launch
        }
        _isUploadingMoment.value = true
        _momentUploadProgress.value = 0.5f
        val res = chatSplitRepo.postAppCardDailyMoment(
            authorName = social.displayName.ifBlank { "Pengguna LifeLedger" },
            authorFriendCode = social.friendCode,
            acceptedFriendUids = social.acceptedRequestUids,
            card = card,
            caption = caption
        )
        _isUploadingMoment.value = false
        _momentUploadProgress.value = 0f
        res.onSuccess {
            onSuccess()
            _toastMessage.emit("Kartu berhasil dibagikan ke Status & Story!")
        }.onFailure { err ->
            val msg = err.message?.takeIf { it.isNotBlank() && err !is FirebaseFirestoreException }
                ?: friendlyFirestoreMessage(err)
            _toastMessage.emit("Gagal membagikan ke Status: $msg")
        }
    }

    fun editChatMessage(
        friendUid: String,
        message: RemoteChatMessage,
        newText: String
    ) = viewModelScope.launch {
        val isLatest = _activeChatMessages.value.lastOrNull()?.messageId == message.messageId
        chatSplitRepo.editChatMessage(
            friendUid = friendUid,
            messageId = message.messageId,
            newText = newText,
            isLatestMessage = isLatest
        ).onSuccess {
            _toastMessage.emit("Pesan diperbarui.")
        }.onFailure { err ->
            _toastMessage.emit(friendlyFirestoreMessage(err))
        }
    }

    fun deleteChatMessage(
        friendUid: String,
        message: RemoteChatMessage
    ) = viewModelScope.launch {
        val isLatest = _activeChatMessages.value.lastOrNull()?.messageId == message.messageId
        chatSplitRepo.deleteChatMessage(
            friendUid = friendUid,
            messageId = message.messageId,
            isLatestMessage = isLatest
        ).onSuccess {
            _toastMessage.emit("Pesan telah dihapus.")
        }.onFailure { err ->
            _toastMessage.emit(friendlyFirestoreMessage(err))
        }
    }

    fun postDailyMoment(imageUri: android.net.Uri, caption: String, onSuccess: () -> Unit = {}) = viewModelScope.launch {
        val social = _socialState.value
        if (!social.isSignedIn || social.uid.isBlank()) {
            _toastMessage.emit("Silakan masuk dengan Google terlebih dahulu.")
            return@launch
        }
        _isUploadingMoment.value = true
        _momentUploadProgress.value = 0.08f
        val compressed = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            SocialMediaHelper.compressImageToJpegBytes(container.appContext, imageUri)
        }
        if (compressed == null) {
            _isUploadingMoment.value = false
            _momentUploadProgress.value = 0f
            _toastMessage.emit("Gagal membaca atau mengompresi foto momen.")
            return@launch
        }
        val res = chatSplitRepo.uploadAndCreateDailyMoment(
            authorName = social.displayName.ifBlank { "Pengguna LifeLedger" },
            authorFriendCode = social.friendCode,
            acceptedFriendUids = social.acceptedRequestUids,
            jpegBytes = compressed,
            caption = caption,
            onProgress = { pct -> _momentUploadProgress.value = pct }
        )
        _isUploadingMoment.value = false
        _momentUploadProgress.value = 0f
        res.onSuccess {
            onSuccess()
            _toastMessage.emit("Momen harian berhasil dibagikan ke teman dekat!")
        }.onFailure { err ->
            val msg = err.message?.takeIf { it.isNotBlank() && err !is FirebaseFirestoreException }
                ?: friendlyFirestoreMessage(err)
            _toastMessage.emit("Gagal mengunggah momen: $msg")
        }
    }

    fun markMomentViewed(moment: RemoteDailyMoment) = viewModelScope.launch {
        val uid = _socialState.value.uid
        if (uid.isBlank() || moment.authorUid == uid || uid in moment.viewedByUids) return@launch
        chatSplitRepo.markDailyMomentViewed(moment.momentId)
    }

    fun toggleMomentReaction(moment: RemoteDailyMoment, emoji: String) = viewModelScope.launch {
        chatSplitRepo.toggleMomentReaction(moment.momentId, moment.reactions, emoji)
            .onFailure { err -> _toastMessage.emit(friendlyFirestoreMessage(err)) }
    }

    fun deleteDailyMoment(moment: RemoteDailyMoment) = viewModelScope.launch {
        chatSplitRepo.deleteDailyMoment(moment.momentId, moment.mediaPath)
            .onSuccess { _toastMessage.emit("Momen harian dihapus.") }
            .onFailure { err -> _toastMessage.emit(friendlyFirestoreMessage(err)) }
    }

    fun createSplitBill(
        title: String,
        subtotalAmount: Long,
        taxOrFeeAmount: Long,
        splitMethod: String,
        participantsWithShares: Map<String, Pair<String, Long>>,
        originFriendUid: String? = null,
        onSuccess: () -> Unit = {}
    ) = viewModelScope.launch {
        val social = _socialState.value
        val uid = social.uid
        if (uid.isBlank()) {
            _toastMessage.emit("Silakan masuk dengan Google terlebih dahulu.")
            return@launch
        }
        val unaccepted = participantsWithShares.keys.filter { it != uid && it !in social.acceptedRequestUids }
        if (unaccepted.isNotEmpty()) {
            _toastMessage.emit("Split Bill hanya bisa dibuat bersama teman yang sudah saling menerima permintaan pertemanan.")
            return@launch
        }
        val creatorName = social.displayName.ifBlank { "Pengguna" }
        chatSplitRepo.createSplitBill(
            creatorName = creatorName,
            title = title,
            subtotalAmount = subtotalAmount,
            taxOrFeeAmount = taxOrFeeAmount,
            splitMethod = splitMethod,
            participantsWithShares = participantsWithShares,
            originFriendUid = originFriendUid
        ).onSuccess { bill ->
            // Immediately sync local Room Piutang for every friend participant
            bill.participantUids.filter { it != uid }.forEach { pUid ->
                val share = bill.shares[pUid] ?: 0L
                if (share > 0L) {
                    repo.createSplitBillPiutangIfAbsent(
                        billId = bill.billId,
                        participantUid = pUid,
                        personName = bill.participantNames[pUid] ?: "Teman",
                        amount = share,
                        note = "Split Bill: ${bill.title}"
                    )
                }
            }
            onSuccess()
            _toastMessage.emit("Split Bill dibuat & Piutang lokal dicatat otomatis!")
        }.onFailure { err ->
            val msg = err.message?.takeIf { it.isNotBlank() && err !is FirebaseFirestoreException }
                ?: friendlyFirestoreMessage(err)
            _toastMessage.emit(msg)
        }
    }

    fun markSplitBillWaitingPaid(bill: RemoteSplitBill) = viewModelScope.launch {
        chatSplitRepo.markSplitBillWaitingConfirmation(bill)
            .onSuccess {
                _toastMessage.emit("Status diperbarui: Menunggu Konfirmasi pembuat tagihan.")
            }
            .onFailure { err ->
                _toastMessage.emit(friendlyFirestoreMessage(err))
            }
    }

    fun confirmSplitBillPaid(
        bill: RemoteSplitBill,
        participantUid: String,
        receiveAccountId: Long?
    ) = viewModelScope.launch {
        chatSplitRepo.confirmSplitBillParticipantPaid(bill, participantUid)
            .onSuccess { allPaid ->
                val friendName = bill.participantNames[participantUid] ?: "Teman"
                val shareAmount = bill.shares[participantUid] ?: 0L
                repo.markSplitBillPiutangPaid(
                    billId = bill.billId,
                    participantUid = participantUid,
                    personName = friendName,
                    fallbackAmount = shareAmount,
                    receiveAccountId = receiveAccountId,
                    note = "Lunas Split Bill: ${bill.title}"
                )
                WidgetUpdater.refreshAll(container.appContext)
                _toastMessage.emit(
                    if (allPaid) "Pembayaran dikonfirmasi! Split Bill Lunas semua & saldo bertambah."
                    else "Pembayaran $friendName dikonfirmasi Lunas & Piutang lokal diperbarui."
                )
            }
            .onFailure { err ->
                _toastMessage.emit(friendlyFirestoreMessage(err))
            }
    }

    fun deleteSplitBill(bill: RemoteSplitBill) = viewModelScope.launch {
        chatSplitRepo.deleteSplitBill(bill.billId)
            .onSuccess {
                _splitBills.update { current -> current.filterNot { it.billId == bill.billId } }
                _toastMessage.emit("Split Bill \"${bill.title}\" dihapus.")
            }
            .onFailure { err ->
                val msg = err.message?.takeIf { it.isNotBlank() && err !is FirebaseFirestoreException }
                    ?: friendlyFirestoreMessage(err)
                _toastMessage.emit(msg)
            }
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
