package com.example.ui.settings

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.core.model.AccentPalette
import com.example.core.model.FontScaleOption
import com.example.core.model.ThemeMode
import com.example.core.util.formatDateTime
import com.example.data.social.SocialUiState
import com.example.notification.BankNotificationListenerService
import com.example.notification.NotificationTxParser
import com.example.security.BiometricAuthHelper
import com.example.ui.components.IconCircleBadge
import com.example.ui.finance.WishlistCalculatorDialog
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

    // Accordion expanded state — collapsed by default for a clean, uncluttered overview
    var expandedKey by rememberSaveable { mutableStateOf<String?>(null) }
    fun toggleSection(key: String) {
        expandedKey = if (expandedKey == key) null else key
    }

    var showPinDialog by remember { mutableStateOf(false) }
    var newPin by remember { mutableStateOf("") }
    var confirmRemovePin by remember { mutableStateOf(false) }
    var showWishlistCalc by remember { mutableStateOf(false) }
    var showCycleDayDialog by remember { mutableStateOf(false) }
    var cycleDayDraft by remember { mutableStateOf(prefs.paydayCycleStartDay.toString()) }
    var showNightTimeDialog by remember { mutableStateOf(false) }
    var nightTimeDraft by remember { mutableStateOf(prefs.nightTxReminderTime) }
    var freshStartStep by remember { mutableStateOf(0) }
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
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

            // Mode Demo banner (shown only while in Demo Mode)
            if (prefs.isDemoMode) {
                item {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.35f)),
                        tonalElevation = 0.dp,
                        shadowElevation = 0.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_demo_mode_banner")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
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
                                        text = "Keluar untuk masuk akun Google & mulai database kosong.",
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

            // Compact Account & Social row card (flat, single crisp border)
            item {
                Surface(
                    onClick = onOpenSocial,
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)),
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_open_social_button")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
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
                                    "Akun & Sosial (Opsional)"
                                },
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (socialState.isSignedIn) {
                                    "Kode: ${socialState.friendCode.ifBlank { "..." }} • Keuangan tetap lokal"
                                } else {
                                    "Mode Tamu • Ketuk untuk masuk Google"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // 1. Tampilan
            item {
                SettingsAccordionGroup(
                    icon = Icons.Outlined.Palette,
                    title = "Tampilan",
                    subtitle = "${prefs.themeMode.label} • ${prefs.accentPalette.label} • Teks ${prefs.fontScale.label}",
                    expanded = expandedKey == "appearance",
                    onToggle = { toggleSection("appearance") },
                    testTag = "settings_group_appearance"
                ) {
                    Text("Tema Aplikasi", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = prefs.themeMode == mode,
                                onClick = { vm.setThemeMode(mode) },
                                label = { Text(mode.label) }
                            )
                        }
                    }
                    SettingsDivider()
                    Text("Warna Aksen", style = MaterialTheme.typography.labelLarge)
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
                    SettingsDivider()
                    Text("Ukuran Teks", style = MaterialTheme.typography.labelLarge)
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
                    SettingsDivider()
                    SettingSwitchRow(
                        title = "Mode Privasi (Sembunyikan Saldo)",
                        subtitle = "Ganti semua angka nominal dengan ••••••",
                        checked = prefs.isPrivacyEnabled,
                        onCheckedChange = { vm.togglePrivacyMode() }
                    )
                }
            }

            // 2. Keuangan & Modul
            item {
                val activeModules = listOfNotNull(
                    if (prefs.modulePulsaEnabled) "Pulsa" else null,
                    if (prefs.moduleInvestmentsEnabled) "Investasi" else null,
                    if (prefs.moduleSocialEnabled) "Sosial" else null
                )
                SettingsAccordionGroup(
                    icon = Icons.Outlined.AccountBalanceWallet,
                    title = "Keuangan & Modul",
                    subtitle = "${state.finance.accounts.size} rekening • ${state.finance.categories.size} kategori • Siklus tgl ${prefs.paydayCycleStartDay}" +
                        if (activeModules.isNotEmpty()) " (${activeModules.joinToString(", ")})" else "",
                    expanded = expandedKey == "finance",
                    onToggle = { toggleSection("finance") },
                    testTag = "settings_group_finance"
                ) {
                    SettingsActionRow(
                        icon = Icons.Outlined.AccountBalanceWallet,
                        title = "Kelola Rekening / Dompet",
                        subtitle = "${state.finance.accounts.size} rekening aktif",
                        onClick = onOpenManageAccounts,
                        testTag = "settings_manage_accounts"
                    )
                    SettingsDivider()
                    SettingsActionRow(
                        icon = Icons.Outlined.Category,
                        title = "Kelola Kategori Custom",
                        subtitle = "${state.finance.categories.size} kategori tersedia",
                        onClick = onOpenManageCategories,
                        testTag = "settings_manage_categories"
                    )
                    SettingsDivider()
                    SettingSwitchRow(
                        title = "Modul Bisnis Pulsa",
                        subtitle = "Tab Bisnis Pulsa & saldo bisnis (data aman saat OFF)",
                        checked = prefs.modulePulsaEnabled,
                        onCheckedChange = { vm.setModulePulsaEnabled(it) }
                    )
                    SettingsDivider()
                    SettingSwitchRow(
                        title = "Modul Investasi",
                        subtitle = "Tab Investasi & portofolio (data aman saat OFF)",
                        checked = prefs.moduleInvestmentsEnabled,
                        onCheckedChange = { vm.setModuleInvestmentsEnabled(it) }
                    )
                    SettingsDivider()
                    SettingSwitchRow(
                        title = "Modul Sosial & Momen",
                        subtitle = "Tab Sosial, chat teman, split bill & momen harian",
                        checked = prefs.moduleSocialEnabled,
                        onCheckedChange = { vm.setModuleSocialEnabled(it) }
                    )
                    SettingsDivider()
                    SettingSwitchRow(
                        title = "Target Tabungan & Batas Anggaran",
                        subtitle = "Progress tabungan & limit per kategori",
                        checked = prefs.goalsBudgetEnabled,
                        onCheckedChange = { vm.setGoalsBudgetEnabled(it) }
                    )
                    if (prefs.goalsBudgetEnabled) {
                        TextButton(
                            onClick = onOpenGoalsBudgets,
                            modifier = Modifier.testTag("settings_open_goals_btn")
                        ) { Text("Kelola Tabungan & Anggaran →") }
                    }
                    SettingsDivider()
                    SettingSwitchRow(
                        title = "Pengingat Tagihan Rutin (H-3)",
                        subtitle = "Kartu pengingat & notifikasi harian",
                        checked = prefs.recurringBillsEnabled,
                        onCheckedChange = {
                            if (it) ensureNotificationPermission()
                            vm.setRecurringBillsEnabled(it)
                        }
                    )
                    if (prefs.recurringBillsEnabled) {
                        TextButton(
                            onClick = onOpenRecurringBills,
                            modifier = Modifier.testTag("settings_open_bills_btn")
                        ) { Text("Kelola Tagihan Rutin →") }
                    }
                    SettingsDivider()
                    SettingSwitchRow(
                        title = "Kalkulator Target Beli (Wishlist)",
                        subtitle = "Hitung estimasi tanggal nabung barang",
                        checked = prefs.wishlistCalcEnabled,
                        onCheckedChange = { vm.setWishlistCalcEnabled(it) }
                    )
                    if (prefs.wishlistCalcEnabled) {
                        TextButton(
                            onClick = { showWishlistCalc = true },
                            modifier = Modifier.testTag("settings_open_wishlist_btn")
                        ) { Text("Buka Kalkulator Wishlist →") }
                    }
                    SettingsDivider()
                    Text("Tanggal Mulai Siklus Bulanan", style = MaterialTheme.typography.labelLarge)
                    Text(
                        text = if (prefs.paydayCycleStartDay == 1) "Default: tanggal 1 (bulan kalender)."
                        else "Aktif: setiap tanggal ${prefs.paydayCycleStartDay}.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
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
                    Spacer(Modifier.height(10.dp))
                    FilledTonalButton(
                        onClick = { vm.loadQuickStarterTemplates() },
                        modifier = Modifier.fillMaxWidth().testTag("settings_load_templates_btn")
                    ) {
                        Text("Muat Template Awal (Kategori & Kebiasaan)")
                    }
                }
            }

            // 3. Keamanan & Privasi
            item {
                val lockCount = listOf(prefs.lockInvestments, prefs.lockDebts, prefs.lockJournal).count { it }
                val secSummary = buildString {
                    append(if (prefs.isAppLockEnabled && prefs.pinHash.isNotBlank()) "PIN aktif" else "Tanpa PIN")
                    if (prefs.isBiometricEnabled) append(" • Biometrik")
                    if (lockCount > 0) append(" • $lockCount modul terkunci")
                }
                SettingsAccordionGroup(
                    icon = Icons.Outlined.Lock,
                    title = "Keamanan & Privasi",
                    subtitle = secSummary,
                    expanded = expandedKey == "security",
                    onToggle = { toggleSection("security") },
                    testTag = "settings_group_security"
                ) {
                    SettingSwitchRow(
                        title = "Kunci Aplikasi (PIN 6 Digit)",
                        subtitle = if (prefs.pinHash.isNotBlank()) "PIN ter-hash aktif di perangkat" else "Belum ada PIN yang diatur",
                        checked = prefs.isAppLockEnabled,
                        onCheckedChange = { enabled ->
                            if (enabled && prefs.pinHash.isBlank()) showPinDialog = true
                            else vm.setAppLockEnabled(enabled)
                        }
                    )
                    Spacer(Modifier.height(6.dp))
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
                    SettingsDivider()
                    val bioReady = BiometricAuthHelper.canAuthenticate(context)
                    SettingSwitchRow(
                        title = "Sidik Jari / Biometrik",
                        subtitle = if (bioReady) "Tersedia di perangkat ini" else "Sensor belum aktif / tidak tersedia",
                        checked = prefs.isBiometricEnabled,
                        onCheckedChange = { vm.setBiometricEnabled(it) }
                    )
                    SettingsDivider()
                    Text("Kunci per Modul Sensitif", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(2.dp))
                    SettingSwitchRow(
                        title = "Kunci Modul Investasi",
                        subtitle = "Verifikasi PIN/Biometrik saat dibuka",
                        checked = prefs.lockInvestments,
                        onCheckedChange = { enabled ->
                            if (enabled && prefs.pinHash.isBlank()) showPinDialog = true
                            else vm.setLockInvestments(enabled)
                        }
                    )
                    SettingSwitchRow(
                        title = "Kunci Modul Hutang / Piutang",
                        subtitle = "Verifikasi PIN/Biometrik saat dibuka",
                        checked = prefs.lockDebts,
                        onCheckedChange = { enabled ->
                            if (enabled && prefs.pinHash.isBlank()) showPinDialog = true
                            else vm.setLockDebts(enabled)
                        }
                    )
                    SettingSwitchRow(
                        title = "Kunci Modul Jurnal",
                        subtitle = "Verifikasi PIN/Biometrik saat dibuka",
                        checked = prefs.lockJournal,
                        onCheckedChange = { enabled ->
                            if (enabled && prefs.pinHash.isBlank()) showPinDialog = true
                            else vm.setLockJournal(enabled)
                        }
                    )
                }
            }

            // 4. Backup & Data
            item {
                val backupSummary = when {
                    prefs.autoBackupMode == "DAILY" -> "Auto-Backup Harian"
                    prefs.autoBackupMode == "WEEKLY" -> "Auto-Backup Mingguan"
                    prefs.lastBackupAt > 0L -> "Backup: ${formatDateTime(prefs.lastBackupAt)}"
                    else -> "JSON Lokal • Belum pernah backup"
                }
                SettingsAccordionGroup(
                    icon = Icons.Outlined.Backup,
                    title = "Backup & Data",
                    subtitle = backupSummary,
                    expanded = expandedKey == "backup",
                    onToggle = { toggleSection("backup") },
                    testTag = "settings_group_backup"
                ) {
                    Text(
                        text = if (prefs.lastBackupAt > 0L) "Backup terakhir: ${formatDateTime(prefs.lastBackupAt)}"
                        else "Belum pernah backup manual ke JSON.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { exportLauncher.launch("lifeledger_backup.json") },
                            modifier = Modifier.weight(1f).testTag("settings_backup_button")
                        ) {
                            Icon(Icons.Outlined.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Export")
                        }
                        OutlinedButton(
                            onClick = { restoreLauncher.launch(arrayOf("application/json", "*/*")) },
                            modifier = Modifier.weight(1f).testTag("settings_restore_button")
                        ) {
                            Icon(Icons.Outlined.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Import")
                        }
                    }
                    SettingsDivider()
                    SettingSwitchRow(
                        title = "Backup via Share Sheet",
                        subtitle = "Tampilkan tombol kirim JSON ke Telegram/Drive",
                        checked = prefs.backupShareSheetEnabled,
                        onCheckedChange = { vm.setBackupShareSheetEnabled(it) }
                    )
                    if (prefs.backupShareSheetEnabled) {
                        FilledTonalButton(
                            onClick = { vm.shareBackupJson(context) },
                            modifier = Modifier.fillMaxWidth().testTag("settings_share_backup_btn")
                        ) {
                            Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Kirim Backup JSON")
                        }
                    }
                    SettingsDivider()
                    Text("Auto-Backup Lokal Terjadwal", style = MaterialTheme.typography.labelLarge)
                    Text(
                        text = "Otomatis ke folder Download/LifeLedger.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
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
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Terakhir: ${formatDateTime(prefs.lastAutoBackupAt)}" +
                                if (prefs.lastAutoBackupPath.isNotBlank()) " (${prefs.lastAutoBackupPath})" else "",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    SettingsDivider()
                    SettingsActionRow(
                        icon = Icons.Outlined.SystemUpdate,
                        title = "Cek Update Terbaru",
                        subtitle = "Versi terpasang: v${BuildConfig.VERSION_NAME} (GitHub Releases)",
                        onClick = { vm.checkForAppUpdate(manual = true) },
                        testTag = "settings_check_update_btn"
                    )
                    SettingsDivider()
                    OutlinedButton(
                        onClick = { freshStartStep = 1 },
                        modifier = Modifier.fillMaxWidth().testTag("settings_fresh_start_btn"),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f))
                    ) {
                        Text("Hapus Semua Data (Fresh Start)")
                    }
                }
            }

            // 5. Notifikasi & Widget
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
                val reminderCount = listOf(
                    prefs.scheduleReminderEnabled,
                    prefs.habitReminderEnabled,
                    prefs.journalReminderEnabled,
                    prefs.dailySummaryNotifEnabled,
                    prefs.nightTxReminderEnabled
                ).count { it }
                SettingsAccordionGroup(
                    icon = Icons.Outlined.Notifications,
                    title = "Notifikasi & Widget",
                    subtitle = "$reminderCount pengingat aktif" +
                        if (prefs.notifAutoDetectEnabled) " • Deteksi tx ON" else "",
                    expanded = expandedKey == "notifications",
                    onToggle = { toggleSection("notifications") },
                    testTag = "settings_group_notifications"
                ) {
                    SettingSwitchRow(
                        title = "Widget Minimalis 1 Baris",
                        subtitle = "Saldo ringkas + tombol \"+\" cepat di homescreen",
                        checked = prefs.minimalWidgetEnabled,
                        onCheckedChange = { vm.setMinimalWidgetEnabled(it) }
                    )
                    SettingSwitchRow(
                        title = "Sembunyikan Saldo di Widget",
                        subtitle = "Privasi ekstra di layar utama",
                        checked = prefs.widgetMaskBalances,
                        onCheckedChange = { vm.setWidgetMaskBalances(it) }
                    )
                    SettingsDivider()
                    Text("Pengingat Lokal", style = MaterialTheme.typography.labelLarge)
                    SettingSwitchRow(
                        title = "Pengingat Jadwal",
                        subtitle = "Kanal notifikasi jadwal",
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
                        title = "Rekap Harian (21:00)",
                        subtitle = "Ringkasan keuangan, habit & mood malam",
                        checked = prefs.dailySummaryNotifEnabled,
                        onCheckedChange = {
                            if (it) ensureNotificationPermission()
                            vm.setDailySummaryNotifEnabled(it)
                        }
                    )
                    SettingSwitchRow(
                        title = "Pengingat Catat Malam",
                        subtitle = "Pukul ${prefs.nightTxReminderTime} jika belum ada transaksi",
                        checked = prefs.nightTxReminderEnabled,
                        onCheckedChange = {
                            if (it) ensureNotificationPermission()
                            vm.setNightTxReminder(it)
                        }
                    )
                    if (prefs.nightTxReminderEnabled) {
                        TextButton(
                            onClick = {
                                nightTimeDraft = prefs.nightTxReminderTime
                                showNightTimeDialog = true
                            },
                            modifier = Modifier.testTag("settings_night_reminder_time_btn")
                        ) { Text("Ubah Jam Pengingat (${prefs.nightTxReminderTime})") }
                    }
                    SettingsDivider()
                    SettingSwitchRow(
                        title = "Deteksi Transaksi dari Notifikasi",
                        subtitle = "Membaca notif bank/e-wallet terpilih menjadi draf",
                        checked = prefs.notifAutoDetectEnabled,
                        onCheckedChange = { enabled ->
                            if (enabled) ensureNotificationPermission()
                            vm.setNotifAutoDetectEnabled(enabled)
                        }
                    )
                    if (prefs.notifAutoDetectEnabled) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (hasNotifAccess) "Akses notifikasi: Aktif"
                            else "Akses notifikasi: Belum diizinkan di Android",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (hasNotifAccess) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                        )
                        Spacer(Modifier.height(6.dp))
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
                        Spacer(Modifier.height(8.dp))
                        Text("Aplikasi Bank / E-Wallet", style = MaterialTheme.typography.labelMedium)
                        Spacer(Modifier.height(4.dp))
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

            // Hidden 7-tap developer debug version footer
            item {
                Spacer(Modifier.height(6.dp))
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
                        .padding(vertical = 12.dp, horizontal = 12.dp)
                        .testTag("settings_version_footer"),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "LifeLedger v${BuildConfig.VERSION_NAME}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = com.example.data.update.AppUpdateChecker.CURRENT_VERSION_CHANGELOG,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                            textAlign = TextAlign.Center
                        )
                    }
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
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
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
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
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
                    Icon(Icons.Outlined.BugReport, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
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
                    ) { Text("+100 XP") }
                    FilledTonalButton(
                        onClick = { vm.debugAddCoins(100L) },
                        modifier = Modifier.fillMaxWidth().testTag("dev_debug_add_coins_btn")
                    ) { Text("+100 Koin") }
                    FilledTonalButton(
                        onClick = { vm.debugAddStreakFreeze() },
                        modifier = Modifier.fillMaxWidth().testTag("dev_debug_add_freeze_btn")
                    ) { Text("+1 Streak Freeze") }
                    OutlinedButton(
                        onClick = { vm.debugResetDailyMissions() },
                        modifier = Modifier.fillMaxWidth().testTag("dev_debug_reset_missions_btn")
                    ) { Text("Reset Misi Harian") }
                    OutlinedButton(
                        onClick = { vm.debugSimulateMissedDay() },
                        modifier = Modifier.fillMaxWidth().testTag("dev_debug_simulate_missed_day_btn")
                    ) { Text("Simulasikan Hari Terlewat") }
                    OutlinedButton(
                        onClick = { vm.checkForAppUpdate(manual = true) },
                        modifier = Modifier.fillMaxWidth().testTag("dev_debug_check_update_btn")
                    ) { Text("Cek Update Manual") }
                }
            },
            confirmButton = {
                Button(onClick = { showDevDebugDialog = false }) { Text("Tutup") }
            }
        )
    }
}

@Composable
private fun SettingsAccordionGroup(
    icon: ImageVector,
    title: String,
    subtitle: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    testTag: String,
    content: @Composable ColumnScope.() -> Unit
) {
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        label = "accordion_arrow"
    )
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(
            width = 1.dp,
            color = if (expanded) MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.48f)
        ),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggle)
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .testTag(testTag),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                IconCircleBadge(
                    icon = icon,
                    tint = MaterialTheme.colorScheme.primary,
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                    size = 40.dp,
                    iconSize = 20.dp
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = Icons.Outlined.ExpandMore,
                    contentDescription = if (expanded) "Tutup $title" else "Buka $title",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.rotate(rotation)
                )
            }
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
                ) {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                        modifier = Modifier.padding(bottom = 12.dp)
                    )
                    content()
                }
            }
        }
    }
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(
            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SettingsDivider() {
    HorizontalDivider(
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
        modifier = Modifier.padding(vertical = 10.dp)
    )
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
