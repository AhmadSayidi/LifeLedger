package com.example.ui.state

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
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
import com.example.domain.usecase.BalanceCalculator
import com.example.notification.HabitAlarmScheduler
import com.example.notification.ScheduleReminderScheduler
import com.example.security.PinHasher
import com.example.widget.WidgetUpdater
import com.example.worker.AutoBackupScheduler
import com.example.worker.DailySummaryScheduler
import com.example.worker.RecurringBillReminderScheduler
import java.io.File
import kotlin.math.roundToLong
import kotlinx.coroutines.Dispatchers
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
        repo.pendingNotificationDrafts
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        Phase5Bundle(
            customerNotes = values[0] as List<CustomerNoteEntity>,
            savingGoals = values[1] as List<SavingGoalEntity>,
            categoryBudgets = values[2] as List<CategoryBudgetEntity>,
            recurringBills = values[3] as List<RecurringBillEntity>,
            pulsaCostHistory = values[4] as List<PulsaCostHistoryEntity>,
            notificationDrafts = values[5] as List<NotificationTxDraftEntity>
        )
    }

    val uiState: StateFlow<MainUiState> = combine(
        financeFlow,
        lifeFlow,
        phase5Flow,
        prefsStore.preferences
    ) { finance, life, p5, prefs ->
        MainUiState(
            finance = finance.copy(
                customerNotes = p5.customerNotes,
                savingGoals = p5.savingGoals,
                categoryBudgets = p5.categoryBudgets,
                recurringBills = p5.recurringBills,
                pulsaCostHistory = p5.pulsaCostHistory,
                notificationDrafts = p5.notificationDrafts
            ),
            life = life,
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
        val notificationDrafts: List<NotificationTxDraftEntity>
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
        WidgetUpdater.refreshAll(container.appContext)
        _toastMessage.emit(
            if (reason.isBlank()) "Penanda libur/cuti pada $isoDate dihapus."
            else "Tanggal $isoDate ditandai sebagai ${reason.lowercase().replaceFirstChar { it.uppercase() }} (streak aman)."
        )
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

    fun completeOnboarding(
        pulsaEnabled: Boolean,
        investmentsEnabled: Boolean,
        loadTemplates: Boolean
    ) = viewModelScope.launch {
        prefsStore.setOnboardingCompleted(pulsaEnabled, investmentsEnabled)
        if (loadTemplates) {
            val (cats, habits) = repo.loadQuickStarterTemplates()
            if (cats > 0 || habits > 0) {
                _toastMessage.emit("Siap digunakan! $cats kategori & $habits kebiasaan awal ditambahkan.")
            } else {
                _toastMessage.emit("Profil disimpan. Selamat datang di LifeLedger!")
            }
        } else {
            _toastMessage.emit("Profil disimpan. Selamat datang di LifeLedger!")
        }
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

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return LifeLedgerViewModel(container) as T
            }
        }
    }
}
