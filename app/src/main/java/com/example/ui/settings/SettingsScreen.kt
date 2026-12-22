package com.example.ui.settings

import android.Manifest
import android.os.Build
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Restore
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.core.model.ThemeMode
import com.example.core.util.formatDateTime
import com.example.security.BiometricAuthHelper
import com.example.ui.components.IconCircleBadge
import com.example.ui.components.LedgerCard
import com.example.ui.components.SectionHeader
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
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val prefs = state.prefs
    var showPinDialog by remember { mutableStateOf(false) }
    var newPin by remember { mutableStateOf("") }
    var confirmRemovePin by remember { mutableStateOf(false) }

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
