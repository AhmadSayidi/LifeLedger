package com.example.ui.settings

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Surface
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import com.example.BuildConfig
import com.example.core.model.AccentPalette
import com.example.core.model.FontScaleOption
import com.example.core.model.ThemeMode
import com.example.core.util.formatDateTime
import com.example.notification.BankNotificationListenerService
import com.example.notification.NotificationTxParser
import com.example.security.BiometricAuthHelper
import com.example.ui.components.IconCircleBadge
import com.example.ui.components.LedgerCard
import com.example.ui.components.SectionHeader
import com.example.ui.finance.WishlistCalculatorDialog
import com.example.data.social.SocialUiState
import com.example.ui.state.LifeLedgerViewModel
import com.example.ui.state.MainUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    state: MainUiState,
    vm: LifeLedgerViewModel,
    onBack: () -> Unit,
    onOpenManageAccounts: () -> Unit,
    onOpenManageCategories: () -> Unit,
    onOpenGoalsBudgets: () -> Unit,
    onOpenRecurringBills: () -> Unit,
    socialState: SocialUiState = SocialUiState(),
    onOpenSocial: () -> Unit = {},
    onExitDemoMode: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val prefs = state.prefs
    var showPinDialog by remember { mutableStateOf(false) }
    var newPin by remember { mutableStateOf("") }
    var confirmRemovePin by remember { mutableStateOf(false) }
    var showWishlistCalc by remember { mutableStateOf(false) }
    var showCycleDayDialog by remember { mutableStateOf(false) }
    var cycleDayDraft by remember { mutableStateOf(prefs.paydayCycleStartDay.toString()) }
    var showNightTimeDialog by remember { mutableStateOf(false) }
    var nightTimeDraft by remember { mutableStateOf(prefs.nightTxReminderTime) }
    var freshStartStep by remember { mutableStateOf(0) } // 0=none, 1=warn, 2=final confirm
    var versionTapCount by remember { mutableIntStateOf(0) }
    var lastVersionTapAt by remember { mutableStateOf(0L) }
    var showDevDebugDialog by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) vm.exportBackup(uri)
    }

    val restoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) vm.restoreBackup(uri)
    }

    val notificationPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> }

    fun ensureNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("settings_back_button")) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Kembali")
                    }
                    Text("Pengaturan", style = MaterialTheme.typography.headlineSmall)
                }
            }

            // Mode Demo banner inside Settings
            if (prefs.isDemoMode) {
                item {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_demo_mode_banner")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Info,
                                    contentDescription = "Mode Demo aktif",
                                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Sedang dalam Mode Demo",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                    Text(
                                        text = "Keluar dari data contoh untuk masuk dengan akun Google & mulai dari database kosong.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f)
                                    )
                                }
                            }
                            Button(
                                onClick = onExitDemoMode,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("settings_exit_demo_button")
                            ) {
                                Text("Keluar dari Mode Demo & Mulai Baru")
                            }
                        }
                    }
                }
            }

            // Account & Online Social (Optional Hybrid Mode)
            item { SectionHeader(title = "Akun & Sosial (Opsional)") }
            item {
                LedgerCard(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        IconCircleBadge(
                            icon = Icons.Outlined.Group,
                            contentDescription = "Akun & Sosial",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            containerColor = MaterialTheme.colorScheme.primaryContainer
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (socialState.isSignedIn) {
                                    socialState.displayName.ifBlank { "Akun Google Terhubung" }
                                } else {
                                    "Mode Tamu (Offline)"
                                },
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = if (socialState.isSignedIn) {
                                    "Kode: ${socialState.friendCode.ifBlank { "Menyiapkan..." }} • Data keuangan tetap lokal"
                                } else {
                                    "Masuk Google untuk Kode Teman & Leaderboard XP. Keuangan tetap 100% lokal."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = onOpenSocial,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_open_social_button")
                    ) {
                        Text(if (socialState.isSignedIn) "Buka Teman & Leaderboard" else "Masuk / Kelola Akun Sosial")
                    }
                }
            }

            // Appearance & Privacy
            item { SectionHeader(title = "Tampilan & Privasi") }
            item {
                LedgerCard {
                    Text("Tema Aplikasi", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = prefs.themeMode == mode,
                                onClick = { vm.setThemeMode(mode) },
                                label = { Text(mode.label) }
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("Warna Aksen", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        AccentPalette.entries.forEach { palette ->
                            FilterChip(
                                selected = prefs.accentPalette == palette,
                                onClick = { vm.setAccentPalette(palette) },
                                modifier = Modifier.testTag("settings_palette_${palette.name.lowercase()}"),
                                leadingIcon = {
                                    Box(
                                        modifier = Modifier
                                            .size(14.dp)
                                            .clip(CircleShape)
                                            .background(Color(palette.swatchHex))
                                    )
                                },
                                label = { Text(palette.label) }
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("Ukuran Teks", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FontScaleOption.entries.forEach { option ->
                            FilterChip(
                                selected = prefs.fontScale == option,
                                onClick = { vm.setFontScale(option) },
                                modifier = Modifier.testTag("settings_font_${option.name.lowercase()}"),
                                label = { Text(option.label) }
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    SettingSwitchRow(
                        title = "Mode Privasi (Sembunyikan Saldo)",
                        subtitle = "Ganti semua angka nominal dengan ••••••",
                        checked = prefs.isPrivacyEnabled,
                        onCheckedChange = { vm.togglePrivacyMode() }
                    )
                }
            }

            // Data management
            item { SectionHeader(title = "Rekening & Kategori Custom") }
            item {
                LedgerCard(onClick = onOpenManageAccounts, modifier = Modifier.testTag("settings_manage_accounts")) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconCircleBadge(
                            icon = Icons.Outlined.AccountBalanceWallet,
                            tint = MaterialTheme.colorScheme.primary,
                            containerColor = MaterialTheme.colorScheme.primaryContainer
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Kelola Rekening / Dompet", style = MaterialTheme.typography.titleSmall)
                            Text("${state.finance.accounts.size} rekening aktif (Pribadi, Bisnis, Investasi)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            item {
                LedgerCard(onClick = onOpenManageCategories, modifier = Modifier.testTag("settings_manage_categories")) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconCircleBadge(
                            icon = Icons.Outlined.Category,
                            tint = MaterialTheme.colorScheme.primary,
                            containerColor = MaterialTheme.colorScheme.primaryContainer
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Kelola Kategori Custom", style = MaterialTheme.typography.titleSmall)
                            Text("${state.finance.categories.size} kategori (Pemasukan, Pengeluaran, Investasi)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            // Modul Keuangan (Optional toggles, Payday Cycle, Starter Template)
            item { SectionHeader(title = "Modul Keuangan") }
            item {
                LedgerCard {
                    SettingSwitchRow(
                        title = "Aktifkan Modul Bisnis Pulsa",
                        subtitle = "Tampilkan tab Bisnis Pulsa, rekening Bisnis & saldo bisnis di Home (data tetap aman saat OFF)",
                        checked = prefs.modulePulsaEnabled,
                        onCheckedChange = { vm.setModulePulsaEnabled(it) }
                    )
                    SettingSwitchRow(
                        title = "Aktifkan Modul Investasi",
                        subtitle = "Tampilkan tab Investasi, rekening Investasi & nilai pasar di Home (data tetap aman saat OFF)",
                        checked = prefs.moduleInvestmentsEnabled,
                        onCheckedChange = { vm.setModuleInvestmentsEnabled(it) }
                    )
                    SettingSwitchRow(
                        title = "Aktifkan Modul Sosial & Momen",
                        subtitle = "Tampilkan tab Sosial di navigasi bawah untuk chat teman, split bill & momen harian",
                        checked = prefs.moduleSocialEnabled,
                        onCheckedChange = { vm.setModuleSocialEnabled(it) }
                    )
                    Spacer(Modifier.height(10.dp))
                    Text("Tanggal Mulai Siklus Bulanan", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = if (prefs.paydayCycleStartDay == 1) "Default: setiap tanggal 1 (bulan kalender)."
                        else "Aktif: setiap tanggal ${prefs.paydayCycleStartDay} (mempengaruhi Laporan, Anggaran & Widget Saldo Harian).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(1, 5, 10, 15, 25, 28).forEach { d ->
                            FilterChip(
                                selected = prefs.paydayCycleStartDay == d,
                                onClick = { vm.setPaydayCycleStartDay(d) },
                                label = { Text("Tgl $d") },
                                modifier = Modifier.testTag("settings_cycle_day_$d")
                            )
                        }
                        FilterChip(
                            selected = prefs.paydayCycleStartDay !in listOf(1, 5, 10, 15, 25, 28),
                            onClick = {
                                cycleDayDraft = prefs.paydayCycleStartDay.toString()
                                showCycleDayDialog = true
                            },
                            label = {
                                Text(
                                    if (prefs.paydayCycleStartDay !in listOf(1, 5, 10, 15, 25, 28)) "Tgl ${prefs.paydayCycleStartDay}"
                                    else "Lainnya"
                                )
                            },
                            modifier = Modifier.testTag("settings_cycle_day_custom")
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    FilledTonalButton(
                        onClick = { vm.loadQuickStarterTemplates() },
                        modifier = Modifier.fillMaxWidth().testTag("settings_load_templates_btn")
                    ) {
                        Text("Muat Template Awal (Kategori & Kebiasaan)")
                    }
                }
            }

            // Security (PIN / Biometric)
            item { SectionHeader(title = "Keamanan Aplikasi") }
            item {
                LedgerCard {
                    SettingSwitchRow(
                        title = "Kunci Aplikasi (PIN 6 Digit)",
                        subtitle = if (prefs.pinHash.isNotBlank()) "PIN ter-hash aktif di perangkat" else "Belum ada PIN yang diatur",
                        checked = prefs.isAppLockEnabled,
                        onCheckedChange = { enabled ->
                            if (enabled && prefs.pinHash.isBlank()) showPinDialog = true
                            else vm.setAppLockEnabled(enabled)
                        }
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(onClick = { newPin = ""; showPinDialog = true }) {
                            Icon(Icons.Outlined.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (prefs.pinHash.isBlank()) "Atur PIN" else "Ubah PIN")
                        }
                        if (prefs.pinHash.isNotBlank()) {
                            OutlinedButton(onClick = { confirmRemovePin = true }) {
                                Text("Hapus PIN")
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    val bioReady = BiometricAuthHelper.canAuthenticate(context)
                    SettingSwitchRow(
                        title = "Sidik Jari / Biometrik",
                        subtitle = if (bioReady) "Tersedia di perangkat ini" else "Sensor biometrik belum aktif / tidak tersedia",
                        checked = prefs.isBiometricEnabled,
                        onCheckedChange = { vm.setBiometricEnabled(it) }
                    )
                }
            }

            // Local JSON Backup & Restore
            item { SectionHeader(title = "Backup & Restore JSON Lokal") }
            item {
                LedgerCard {
                    Text(
                        text = if (prefs.lastBackupAt > 0L) "Backup terakhir: ${formatDateTime(prefs.lastBackupAt)}" else "Belum pernah backup manual ke JSON.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { exportLauncher.launch("lifeledger_backup.json") },
                            modifier = Modifier.weight(1f).testTag("settings_backup_button")
                        ) {
                            Icon(Icons.Outlined.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Backup JSON")
                        }
                        OutlinedButton(
                            onClick = { restoreLauncher.launch(arrayOf("application/json", "*/*")) },
                            modifier = Modifier.weight(1f).testTag("settings_restore_button")
                        ) {
                            Icon(Icons.Outlined.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Restore")
                        }
                    }
                    if (prefs.backupShareSheetEnabled) {
                        Spacer(Modifier.height(8.dp))
                        FilledTonalButton(
                            onClick = { vm.shareBackupJson(context) },
                            modifier = Modifier.fillMaxWidth().testTag("settings_share_backup_btn")
                        ) {
                            Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Kirim Backup JSON")
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Text("Auto-Backup Lokal Terjadwal", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = "Menyimpan JSON otomatis ke folder Download/LifeLedger.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            "OFF" to "Nonaktif",
                            "DAILY" to "Harian 22:00",
                            "WEEKLY" to "Mingguan"
                        ).forEach { (code, label) ->
                            FilterChip(
                                selected = prefs.autoBackupMode == code,
                                onClick = { vm.setAutoBackupMode(code) },
                                label = { Text(label) },
                                modifier = Modifier.testTag("settings_autobackup_${code.lowercase()}")
                            )
                        }
                    }
                    if (prefs.lastAutoBackupAt > 0L) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Auto-backup terakhir: ${formatDateTime(prefs.lastAutoBackupAt)}" +
                                if (prefs.lastAutoBackupPath.isNotBlank()) " (${prefs.lastAutoBackupPath})" else "",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    OutlinedButton(
                        onClick = { freshStartStep = 1 },
                        modifier = Modifier.fillMaxWidth().testTag("settings_fresh_start_btn"),
                        colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        )
                    ) {
                        Text("Hapus Semua Data (Fresh Start)")
                    }
                }
            }

            // Optional Phase 5 Modules & Per-Module Locks
            item { SectionHeader(title = "Modul Opsional & Kunci Modul") }
            item {
                LedgerCard {
                    SettingSwitchRow(
                        title = "Target Tabungan & Batas Anggaran",
                        subtitle = "Progress tabungan & limit pengeluaran per kategori",
                        checked = prefs.goalsBudgetEnabled,
                        onCheckedChange = { vm.setGoalsBudgetEnabled(it) }
                    )
                    if (prefs.goalsBudgetEnabled) {
                        OutlinedButton(
                            onClick = onOpenGoalsBudgets,
                            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp).testTag("settings_open_goals_btn")
                        ) { Text("Kelola Tabungan & Anggaran") }
                    }
                    SettingSwitchRow(
                        title = "Pengingat Tagihan Rutin (H-3)",
                        subtitle = "Kartu pengingat di Home & notifikasi lokal harian",
                        checked = prefs.recurringBillsEnabled,
                        onCheckedChange = {
                            if (it) ensureNotificationPermission()
                            vm.setRecurringBillsEnabled(it)
                        }
                    )
                    if (prefs.recurringBillsEnabled) {
                        OutlinedButton(
                            onClick = onOpenRecurringBills,
                            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp).testTag("settings_open_bills_btn")
                        ) { Text("Kelola Tagihan Rutin") }
                    }
                    SettingSwitchRow(
                        title = "Widget Minimalis 1 Baris (Hemat Baterai)",
                        subtitle = "Saldo ringkas tipis + tombol \"+\" cepat di homescreen",
                        checked = prefs.minimalWidgetEnabled,
                        onCheckedChange = { vm.setMinimalWidgetEnabled(it) }
                    )
                    SettingSwitchRow(
                        title = "Kalkulator Target Beli Barang (Wishlist)",
                        subtitle = "Hitung estimasi tanggal nabung tanpa ganggu uang bisnis",
                        checked = prefs.wishlistCalcEnabled,
                        onCheckedChange = { vm.setWishlistCalcEnabled(it) }
                    )
                    if (prefs.wishlistCalcEnabled) {
                        OutlinedButton(
                            onClick = { showWishlistCalc = true },
                            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp).testTag("settings_open_wishlist_btn")
                        ) { Text("Buka Kalkulator Wishlist") }
                    }
                    SettingSwitchRow(
                        title = "Backup & Restore via Share Sheet",
                        subtitle = "Tampilkan tombol Kirim Backup JSON ke Telegram/Drive",
                        checked = prefs.backupShareSheetEnabled,
                        onCheckedChange = { vm.setBackupShareSheetEnabled(it) }
                    )
                    Spacer(Modifier.height(8.dp))
                    Text("Kunci Terpisah per Modul Sensitif", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = "Membutuhkan PIN 6 digit (bisa dipadukan dengan sidik jari).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(4.dp))
                    SettingSwitchRow(
                        title = "Kunci Modul Investasi",
                        subtitle = "Tanya PIN/Biometrik saat membuka tab Investasi",
                        checked = prefs.lockInvestments,
                        onCheckedChange = { enabled ->
                            if (enabled && prefs.pinHash.isBlank()) showPinDialog = true
                            else vm.setLockInvestments(enabled)
                        }
                    )
                    SettingSwitchRow(
                        title = "Kunci Modul Hutang / Piutang",
                        subtitle = "Tanya PIN/Biometrik saat membuka tab Hutang/Piutang",
                        checked = prefs.lockDebts,
                        onCheckedChange = { enabled ->
                            if (enabled && prefs.pinHash.isBlank()) showPinDialog = true
                            else vm.setLockDebts(enabled)
                        }
                    )
                    SettingSwitchRow(
                        title = "Kunci Modul Jurnal",
                        subtitle = "Tanya PIN/Biometrik saat membuka tab Jurnal",
                        checked = prefs.lockJournal,
                        onCheckedChange = { enabled ->
                            if (enabled && prefs.pinHash.isBlank()) showPinDialog = true
                            else vm.setLockJournal(enabled)
                        }
                    )
                }
            }

            // Automation (Opt-in Notification Listener, Default OFF)
            item { SectionHeader(title = "Otomasi (Opsional)") }
            item {
                val hasNotifAccess = remember(prefs.notifAutoDetectEnabled) {
                    BankNotificationListenerService.isNotificationAccessGranted(context)
                }
                val selectedPkgs = remember(prefs.notifAllowedPackagesCsv) {
                    prefs.notifAllowedPackagesCsv
                        .split(',')
                        .map { it.trim() }
                        .filter { it.isNotEmpty() }
                        .toSet()
                }
                LedgerCard {
                    SettingSwitchRow(
                        title = "Deteksi Transaksi dari Notifikasi",
                        subtitle = "Default nonaktif. Membaca notifikasi bank/e-wallet terpilih menjadi Draf Transaksi untuk ditinjau.",
                        checked = prefs.notifAutoDetectEnabled,
                        onCheckedChange = { enabled ->
                            if (enabled) ensureNotificationPermission()
                            vm.setNotifAutoDetectEnabled(enabled)
                        }
                    )
                    if (prefs.notifAutoDetectEnabled) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = if (hasNotifAccess) "Status akses notifikasi: Aktif"
                            else "Status akses notifikasi: Belum diizinkan di Pengaturan Android",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (hasNotifAccess) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(
                                        Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        }
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxWidth().testTag("settings_open_notif_access_btn")
                        ) { Text("Buka Izin Akses Notifikasi") }
                        Spacer(Modifier.height(10.dp))
                        Text("Aplikasi Bank / E-Wallet yang Dipantau", style = MaterialTheme.typography.labelMedium)
                        Spacer(Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            NotificationTxParser.supportedApps.forEach { bank ->
                                val isChecked = bank.packageName in selectedPkgs
                                FilterChip(
                                    selected = isChecked,
                                    onClick = {
                                        val next = if (isChecked) selectedPkgs - bank.packageName else selectedPkgs + bank.packageName
                                        vm.setNotifAllowedPackagesCsv(next.joinToString(","))
                                    },
                                    label = { Text(bank.label) }
                                )
                            }
                        }
                    }
                }
            }

            // Widget & Notifications Framework
            item { SectionHeader(title = "Widget & Notifikasi Lokal") }
            item {
                LedgerCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconCircleBadge(
                            icon = Icons.Outlined.Widgets,
                            tint = MaterialTheme.colorScheme.primary,
                            containerColor = MaterialTheme.colorScheme.primaryContainer
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Homescreen Widget (Siap Glance)", style = MaterialTheme.typography.titleSmall)
                            Text("Tambahkan widget LifeLedger dari layar utama Android.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    SettingSwitchRow(
                        title = "Sembunyikan saldo di Widget",
                        subtitle = "Privasi ekstra di layar utama",
                        checked = prefs.widgetMaskBalances,
                        onCheckedChange = { vm.setWidgetMaskBalances(it) }
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Notifications, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Kanal Pengingat Lokal", style = MaterialTheme.typography.titleSmall)
                    }
                    Spacer(Modifier.height(6.dp))
                    SettingSwitchRow(
                        title = "Pengingat Jadwal",
                        subtitle = "Kanal notifikasi aktif",
                        checked = prefs.scheduleReminderEnabled,
                        onCheckedChange = {
                            if (it) ensureNotificationPermission()
                            vm.setScheduleReminder(it)
                        }
                    )
                    SettingSwitchRow(
                        title = "Pengingat Kebiasaan (Habit)",
                        subtitle = "Jaga streak harian",
                        checked = prefs.habitReminderEnabled,
                        onCheckedChange = {
                            if (it) ensureNotificationPermission()
                            vm.setHabitReminder(it)
                        }
                    )
                    SettingSwitchRow(
                        title = "Refleksi Jurnal Malam",
                        subtitle = "Setiap pukul ${prefs.journalReminderTime}",
                        checked = prefs.journalReminderEnabled,
                        onCheckedChange = {
                            if (it) ensureNotificationPermission()
                            vm.setJournalReminder(it)
                        }
                    )
                    SettingSwitchRow(
                        title = "Notifikasi Rekap Harian (21:00)",
                        subtitle = "Ringkasan keuangan, laba pulsa, habit & mood malam",
                        checked = prefs.dailySummaryNotifEnabled,
                        onCheckedChange = {
                            if (it) ensureNotificationPermission()
                            vm.setDailySummaryNotifEnabled(it)
                        }
                    )
                    SettingSwitchRow(
                        title = "Pengingat Pintar Catat Pengeluaran Malam",
                        subtitle = "Aktif pukul ${prefs.nightTxReminderTime} — hanya muncul jika belum ada transaksi hari ini",
                        checked = prefs.nightTxReminderEnabled,
                        onCheckedChange = {
                            if (it) ensureNotificationPermission()
                            vm.setNightTxReminder(it)
                        }
                    )
                    if (prefs.nightTxReminderEnabled) {
                        OutlinedButton(
                            onClick = {
                                nightTimeDraft = prefs.nightTxReminderTime
                                showNightTimeDialog = true
                            },
                            modifier = Modifier.fillMaxWidth().testTag("settings_night_reminder_time_btn")
                        ) { Text("Ubah Jam Pengingat (${prefs.nightTxReminderTime})") }
                    }
                }
            }

            // App Version Footer (tap 7x consecutively to open hidden dev menu ONLY for allowed developer/debug builds)
            item {
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .clip(MaterialTheme.shapes.small)
                        .clickable {
                            val now = System.currentTimeMillis()
                            versionTapCount = if (now - lastVersionTapAt <= 2_500L) versionTapCount + 1 else 1
                            lastVersionTapAt = now
                            if (versionTapCount >= 7) {
                                versionTapCount = 0
                                if (vm.isDeveloperDebugAllowed()) {
                                    showDevDebugDialog = true
                                }
                            }
                        }
                        .padding(vertical = 14.dp, horizontal = 12.dp)
                        .testTag("settings_version_footer"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "LifeLedger v${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }

    if (showPinDialog) {
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            title = { Text("Atur PIN 6 Digit") },
            text = {
                OutlinedTextField(
                    value = newPin,
                    onValueChange = { if (it.length <= 6) newPin = it.filter(Char::isDigit) },
                    label = { Text("Masukkan 6 angka PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        vm.saveNewPin(newPin)
                        showPinDialog = false
                    },
                    enabled = newPin.length == 6
                ) { Text("Simpan PIN") }
            },
            dismissButton = {
                TextButton(onClick = { showPinDialog = false }) { Text("Batal") }
            }
        )
    }

    if (confirmRemovePin) {
        AlertDialog(
            onDismissRequest = { confirmRemovePin = false },
            title = { Text("Hapus PIN?") },
            text = { Text("Kunci aplikasi dan opsi biometrik akan dinonaktifkan.") },
            confirmButton = {
                Button(onClick = {
                    vm.removePin()
                    confirmRemovePin = false
                }) { Text("Hapus") }
            },
            dismissButton = {
                TextButton(onClick = { confirmRemovePin = false }) { Text("Batal") }
            }
        )
    }

    if (showWishlistCalc) {
        WishlistCalculatorDialog(
            onCopied = { vm.showInfoToast("Hasil target wishlist disalin.") },
            onDismiss = { showWishlistCalc = false }
        )
    }

    if (showCycleDayDialog) {
        val parsed = cycleDayDraft.filter(Char::isDigit).toIntOrNull()
        AlertDialog(
            onDismissRequest = { showCycleDayDialog = false },
            title = { Text("Tanggal Mulai Siklus Bulanan") },
            text = {
                OutlinedTextField(
                    value = cycleDayDraft,
                    onValueChange = { if (it.length <= 2) cycleDayDraft = it.filter(Char::isDigit) },
                    label = { Text("Masukkan tanggal (1–28)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (parsed != null) vm.setPaydayCycleStartDay(parsed.coerceIn(1, 28))
                        showCycleDayDialog = false
                    },
                    enabled = parsed != null && parsed in 1..28
                ) { Text("Simpan") }
            },
            dismissButton = {
                TextButton(onClick = { showCycleDayDialog = false }) { Text("Batal") }
            }
        )
    }

    if (showNightTimeDialog) {
        val valid = Regex("^([01]?\\d|2[0-3]):[0-5]\\d$").matches(nightTimeDraft.trim())
        AlertDialog(
            onDismissRequest = { showNightTimeDialog = false },
            title = { Text("Jam Pengingat Malam") },
            text = {
                OutlinedTextField(
                    value = nightTimeDraft,
                    onValueChange = { if (it.length <= 5) nightTimeDraft = it },
                    label = { Text("Format HH:mm (contoh 20:30)") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val parts = nightTimeDraft.trim().split(":")
                        val formatted = "${parts[0].padStart(2, '0')}:${parts[1].padStart(2, '0')}"
                        vm.setNightTxReminder(true, formatted)
                        showNightTimeDialog = false
                    },
                    enabled = valid
                ) { Text("Simpan") }
            },
            dismissButton = {
                TextButton(onClick = { showNightTimeDialog = false }) { Text("Batal") }
            }
        )
    }

    if (freshStartStep == 1) {
        AlertDialog(
            onDismissRequest = { freshStartStep = 0 },
            title = { Text("Hapus Semua Data?") },
            text = {
                Text("Tindakan ini akan menghapus seluruh transaksi, rekening, hutang/piutang, investasi, kebiasaan, dan jurnal di perangkat ini. Sebaiknya lakukan Backup JSON terlebih dahulu.")
            },
            confirmButton = {
                Button(
                    onClick = { freshStartStep = 2 },
                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier.testTag("fresh_start_step1_confirm")
                ) { Text("Lanjutkan") }
            },
            dismissButton = {
                TextButton(onClick = { freshStartStep = 0 }) { Text("Batal") }
            }
        )
    }

    if (freshStartStep == 2) {
        AlertDialog(
            onDismissRequest = { freshStartStep = 0 },
            title = { Text("Konfirmasi Akhir Fresh Start") },
            text = {
                Text("Data yang dihapus tidak dapat dikembalikan kecuali kamu punya file Backup JSON. Yakin ingin mengosongkan LifeLedger dan mulai dari nol?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        freshStartStep = 0
                        vm.performFreshStart()
                    },
                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier.testTag("fresh_start_step2_confirm")
                ) { Text("Ya, Hapus Semua") }
            },
            dismissButton = {
                TextButton(onClick = { freshStartStep = 0 }) { Text("Batal") }
            }
        )
    }

    if (showDevDebugDialog && vm.isDeveloperDebugAllowed()) {
        val gProfile = state.gamification.profile
        AlertDialog(
            onDismissRequest = { showDevDebugDialog = false },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.BugReport,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text("Menu Debug Developer")
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "v${BuildConfig.VERSION_NAME} (code ${BuildConfig.VERSION_CODE}) • Khusus developer/pengujian internal.\nXP: ${gProfile.totalXp} • Koin: ${gProfile.coins} • Freeze: ${gProfile.streakFreezes}/3 • Streak: ${gProfile.currentAppStreak}h",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FilledTonalButton(
                        onClick = { vm.debugAddXp(100L) },
                        modifier = Modifier.fillMaxWidth().testTag("dev_debug_add_xp_btn")
                    ) {
                        Text("+100 XP")
                    }
                    FilledTonalButton(
                        onClick = { vm.debugAddCoins(100L) },
                        modifier = Modifier.fillMaxWidth().testTag("dev_debug_add_coins_btn")
                    ) {
                        Text("+100 Koin")
                    }
                    FilledTonalButton(
                        onClick = { vm.debugAddStreakFreeze() },
                        modifier = Modifier.fillMaxWidth().testTag("dev_debug_add_freeze_btn")
                    ) {
                        Text("+1 Streak Freeze")
                    }
                    OutlinedButton(
                        onClick = { vm.debugResetDailyMissions() },
                        modifier = Modifier.fillMaxWidth().testTag("dev_debug_reset_missions_btn")
                    ) {
                        Text("Reset Misi Harian")
                    }
                    OutlinedButton(
                        onClick = { vm.debugSimulateMissedDay() },
                        modifier = Modifier.fillMaxWidth().testTag("dev_debug_simulate_missed_day_btn")
                    ) {
                        Text("Simulasikan Hari Terlewat")
                    }
                    OutlinedButton(
                        onClick = { vm.checkForAppUpdate(manual = true) },
                        modifier = Modifier.fillMaxWidth().testTag("dev_debug_check_update_btn")
                    ) {
                        Text("Cek Update Manual")
                    }
                }
            },
            confirmButton = {
                Button(onClick = { showDevDebugDialog = false }) { Text("Tutup") }
            }
        )
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
