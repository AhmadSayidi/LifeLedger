package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoGraph
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Handshake
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Mood
import androidx.compose.material.icons.outlined.NorthEast
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.SouthWest
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.core.model.AccountType
import com.example.core.model.AssetType
import com.example.core.model.CategoryKind
import com.example.core.model.DebtDirection
import com.example.core.model.HabitTargetPeriod
import com.example.core.model.SchedulePriority
import com.example.core.model.TransactionType
import com.example.core.model.TransferLabel
import com.example.core.util.MoneyExpressionEvaluator
import com.example.core.util.formatDateOnly
import com.example.core.util.formatRupiah
import com.example.core.util.formatTimeOnly
import com.example.core.util.moodEmojiAndLabel
import com.example.core.util.sanitizeIndonesianPhone
import com.example.data.local.entity.TransactionEntity
import com.example.ui.state.LifeLedgerViewModel
import com.example.ui.state.MainUiState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.core.util.ReceiptScanner
import java.io.File
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.roundToLong
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class TransactionPrefill(
    val type: TransactionType = TransactionType.PENGELUARAN,
    val amount: Long = 0L,
    val title: String = "",
    val accountId: Long? = null,
    val toAccountId: Long? = null,
    val transferLabel: TransferLabel? = null,
    val adminFeeType: String? = null,
    val adminFeeInput: String? = null,
    val note: String = ""
)

enum class QuickAddMode(val label: String) {
    MENU("Pilih Aksi"),
    TRANSACTION("Transaksi / Transfer"),
    PULSA("Transaksi Pulsa"),
    DEBT("Hutang / Piutang"),
    INVESTMENT("Aset Investasi"),
    MOOD("Catat Mood"),
    ACTIVITY("Log Aktivitas"),
    SCHEDULE("Jadwal Baru"),
    HABIT("Kebiasaan Baru")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickAddSheet(
    state: MainUiState,
    initialMode: QuickAddMode = QuickAddMode.MENU,
    editingTransaction: TransactionEntity? = null,
    transactionPrefill: TransactionPrefill? = null,
    vm: LifeLedgerViewModel,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var mode by remember(initialMode, editingTransaction?.id, transactionPrefill) {
        mutableStateOf(
            if (editingTransaction != null || transactionPrefill != null) QuickAddMode.TRANSACTION
            else initialMode
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = when {
                        editingTransaction != null -> "Edit Transaksi"
                        mode == QuickAddMode.MENU -> "Quick Add"
                        else -> mode.label
                    },
                    style = MaterialTheme.typography.titleLarge
                )
                if (editingTransaction == null && mode != QuickAddMode.MENU) {
                    TextButton(onClick = { mode = QuickAddMode.MENU }) {
                        Text("Kembali")
                    }
                }
            }

            when (mode) {
                QuickAddMode.MENU -> {
                    QuickActionTile("Transaksi / Transfer", "Kalkulator bawaan, Suntik Modal & Tarik Untung", Icons.Outlined.SwapHoriz) { mode = QuickAddMode.TRANSACTION }
                    if (state.prefs.modulePulsaEnabled) {
                        QuickActionTile("Bisnis Pulsa", "Catat manual sesuai 10 kolom Riwayat_Transaksi", Icons.Outlined.PhoneAndroid) { mode = QuickAddMode.PULSA }
                    }
                    if (state.prefs.moduleInvestmentsEnabled) {
                        QuickActionTile("Investasi", "Tambah aset reksadana, saham, emas, dll", Icons.Outlined.AutoGraph) { mode = QuickAddMode.INVESTMENT }
                    }
                    QuickActionTile("Hutang / Piutang", "Catat pinjaman atau tagihan tempo", Icons.Outlined.Handshake) { mode = QuickAddMode.DEBT }
                    QuickActionTile("Mood Hari Ini", "Pilih suasana hati & catatan singkat", Icons.Outlined.Mood) { mode = QuickAddMode.MOOD }
                    QuickActionTile("Log Aktivitas", "Catat kegiatan & durasi menit", Icons.Outlined.History) { mode = QuickAddMode.ACTIVITY }
                    QuickActionTile("Jadwal Baru", "Agenda & pengingat waktu", Icons.Outlined.CalendarToday) { mode = QuickAddMode.SCHEDULE }
                    QuickActionTile("Kebiasaan (Habit)", "Rutinitas harian dengan Streak & Freeze", Icons.Outlined.Repeat) { mode = QuickAddMode.HABIT }
                }
                QuickAddMode.TRANSACTION -> TransactionForm(
                    state = state,
                    editing = editingTransaction,
                    prefill = transactionPrefill,
                    vm = vm,
                    onDone = onDismiss
                )
                QuickAddMode.PULSA -> PulsaForm(state, vm, onDismiss)
                QuickAddMode.DEBT -> DebtForm(state, vm, onDismiss)
                QuickAddMode.INVESTMENT -> InvestmentForm(state, vm, onDismiss)
                QuickAddMode.MOOD -> MoodForm(vm, onDismiss)
                QuickAddMode.ACTIVITY -> ActivityForm(vm, onDismiss)
                QuickAddMode.SCHEDULE -> ScheduleForm(vm, onDismiss)
                QuickAddMode.HABIT -> HabitForm(vm, onDismiss)
            }
        }
    }
}

@Composable
private fun QuickActionTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconCircleBadge(
                icon = icon,
                tint = MaterialTheme.colorScheme.primary,
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                size = 40.dp,
                iconSize = 20.dp
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
private fun TransactionForm(
    state: MainUiState,
    editing: TransactionEntity?,
    prefill: TransactionPrefill?,
    vm: LifeLedgerViewModel,
    onDone: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val accounts = state.finance.accounts
    var type by remember(editing?.id, prefill) { mutableStateOf(editing?.type ?: prefill?.type ?: TransactionType.PENGELUARAN) }
    var transferLabel by remember(editing?.id, prefill) { mutableStateOf(editing?.transferLabel ?: prefill?.transferLabel ?: TransferLabel.NORMAL) }
    var title by remember(editing?.id, prefill) { mutableStateOf(editing?.title ?: prefill?.title.orEmpty()) }
    var expression by remember(editing?.id, prefill) {
        mutableStateOf(
            when {
                editing != null -> editing.amount.toString()
                prefill != null && prefill.amount > 0L -> prefill.amount.toString()
                else -> ""
            }
        )
    }
    var note by remember(editing?.id, prefill) { mutableStateOf(editing?.note ?: prefill?.note.orEmpty()) }
    var occurredAt by remember(editing?.id) { mutableLongStateOf(editing?.occurredAt ?: System.currentTimeMillis()) }
    var receiptPath by remember(editing?.id) { mutableStateOf(editing?.receiptPath.orEmpty()) }
    var isScanningReceipt by remember { mutableStateOf(false) }
    var receiptScanMessage by remember { mutableStateOf<String?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var showFullReceipt by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    fun handleReceiptUri(uri: Uri) {
        isScanningReceipt = true
        receiptScanMessage = null
        scope.launch {
            ReceiptScanner.scanAndSaveReceipt(context, uri)
                .onSuccess { parsed ->
                    receiptPath = parsed.savedImagePath
                    if (parsed.totalAmount > 0L) expression = parsed.totalAmount.toString()
                    if (parsed.merchantName.isNotBlank() && title.isBlank()) title = parsed.merchantName
                    receiptScanMessage = buildString {
                        append("Struk tersimpan")
                        if (parsed.totalAmount > 0L) append(" • Total: ${formatRupiah(parsed.totalAmount)}")
                        if (parsed.merchantName.isNotBlank()) append(" • ${parsed.merchantName}")
                        if (parsed.totalAmount <= 0L && parsed.merchantName.isBlank()) append(" (silakan isi nominal manual)")
                    }
                }
                .onFailure {
                    receiptScanMessage = "Gagal membaca struk: ${it.localizedMessage ?: "error"}"
                }
            isScanningReceipt = false
        }
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        if (success && uri != null) handleReceiptUri(uri)
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val (uri, _) = ReceiptScanner.createTempCameraCaptureUri(context)
            pendingCameraUri = uri
            takePictureLauncher.launch(uri)
        } else {
            receiptScanMessage = "Izin kamera ditolak. Gunakan tombol Galeri untuk memilih foto."
        }
    }

    val galleryPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) handleReceiptUri(uri)
    }

    var accountId by remember(editing?.id, prefill) {
        mutableLongStateOf(editing?.accountId ?: prefill?.accountId ?: accounts.firstOrNull()?.id ?: 0L)
    }
    var toAccountId by remember(editing?.id, prefill) {
        mutableLongStateOf(editing?.toAccountId ?: prefill?.toAccountId ?: accounts.getOrNull(1)?.id ?: accounts.firstOrNull()?.id ?: 0L)
    }

    var adminFeeType by remember(editing?.id, prefill) {
        mutableStateOf(editing?.adminFeeType ?: prefill?.adminFeeType ?: "FIXED")
    }
    var adminFeeInput by remember(editing?.id, prefill) {
        mutableStateOf(
            when {
                editing != null -> {
                    when {
                        editing.adminFeeType == "PERCENT" && editing.adminFeeRate > 0.0 -> {
                            val r = editing.adminFeeRate
                            if (r % 1.0 == 0.0) r.toInt().toString() else r.toString()
                        }
                        editing.adminFeeAmount > 0L -> editing.adminFeeAmount.toString()
                        else -> ""
                    }
                }
                prefill?.adminFeeInput != null -> prefill.adminFeeInput
                else -> ""
            }
        )
    }
    var showPresetManager by remember { mutableStateOf(false) }
    var editingPresetTarget by remember { mutableStateOf<com.example.data.local.entity.TransferPresetEntity?>(null) }

    val filteredCats = state.finance.categories.filter {
        when (type) {
            TransactionType.PEMASUKAN -> it.kind == CategoryKind.PEMASUKAN
            TransactionType.PENGELUARAN -> it.kind == CategoryKind.PENGELUARAN
            TransactionType.TRANSFER -> it.kind == CategoryKind.INVESTASI
        }
    }
    var categoryId by remember(type, editing?.id) {
        mutableStateOf(
            if (editing != null && editing.type == type) editing.categoryId ?: filteredCats.firstOrNull()?.id
            else filteredCats.firstOrNull()?.id
        )
    }

    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TransactionType.entries.forEach { t ->
            FilterChip(
                selected = type == t,
                onClick = { type = t },
                modifier = Modifier.testTag("tx_type_${t.name.lowercase()}"),
                label = { Text(t.label) },
                leadingIcon = {
                    Icon(
                        when (t) {
                            TransactionType.PEMASUKAN -> Icons.Outlined.SouthWest
                            TransactionType.PENGELUARAN -> Icons.Outlined.NorthEast
                            TransactionType.TRANSFER -> Icons.Outlined.SwapHoriz
                        },
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }
            )
        }
    }

    if (type == TransactionType.TRANSFER) {
        Text("Label Transfer Khusus", style = MaterialTheme.typography.labelMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            TransferLabel.entries.forEach { lbl ->
                FilterChip(
                    selected = transferLabel == lbl,
                    onClick = {
                        transferLabel = lbl
                        // Smart account auto-suggestion for Suntik Modal & Tarik Untung
                        val personalAcc = accounts.firstOrNull { it.type == AccountType.PRIBADI }
                        val businessAcc = accounts.firstOrNull { it.type == AccountType.BISNIS }
                        if (lbl == TransferLabel.SUNTIK_MODAL && personalAcc != null && businessAcc != null) {
                            accountId = personalAcc.id
                            toAccountId = businessAcc.id
                        } else if (lbl == TransferLabel.TARIK_UNTUNG && personalAcc != null && businessAcc != null) {
                            accountId = businessAcc.id
                            toAccountId = personalAcc.id
                        }
                    },
                    label = { Text(lbl.label) }
                )
            }
        }
        val presets = state.finance.transferPresets
        Text("Preset Transfer (tahan untuk edit)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            presets.forEach { preset ->
                val badge = formatAdminFeeBadge(preset.adminFeeType, preset.adminFeeValue)
                val labelText = if (preset.name.contains("%") || preset.name.contains("Rp") || preset.adminFeeValue <= 0.0) {
                    preset.name
                } else {
                    "${preset.name} ($badge)"
                }
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(MaterialTheme.shapes.small)
                        .combinedClickable(
                            onClick = {
                                transferLabel = preset.transferLabel
                                val personalAcc = accounts.firstOrNull {
                                    it.name.contains("e-wallet", true) || it.name.contains("dana", true) ||
                                        it.name.contains("ovo", true) || it.name.contains("gopay", true)
                                } ?: accounts.firstOrNull { it.type == AccountType.PRIBADI }
                                val businessAcc = accounts.firstOrNull {
                                    it.type == AccountType.BISNIS &&
                                        (it.name.contains("agen", true) || it.name.contains("server", true) || it.name.contains("pulsa", true))
                                } ?: accounts.firstOrNull { it.type == AccountType.BISNIS }

                                if (preset.fromAccountId != null && accounts.any { it.id == preset.fromAccountId }) {
                                    accountId = preset.fromAccountId
                                } else if (preset.transferLabel == TransferLabel.SUNTIK_MODAL && personalAcc != null) {
                                    accountId = personalAcc.id
                                } else if (preset.transferLabel == TransferLabel.TARIK_UNTUNG && businessAcc != null) {
                                    accountId = businessAcc.id
                                }

                                if (preset.toAccountId != null && accounts.any { it.id == preset.toAccountId }) {
                                    toAccountId = preset.toAccountId
                                } else if (preset.transferLabel == TransferLabel.SUNTIK_MODAL && businessAcc != null) {
                                    toAccountId = businessAcc.id
                                } else if (preset.transferLabel == TransferLabel.TARIK_UNTUNG && personalAcc != null) {
                                    toAccountId = personalAcc.id
                                }

                                adminFeeType = preset.adminFeeType
                                adminFeeInput = when {
                                    preset.adminFeeValue <= 0.0 -> ""
                                    preset.adminFeeType == "FIXED" -> preset.adminFeeValue.toLong().toString()
                                    preset.adminFeeValue % 1.0 == 0.0 -> preset.adminFeeValue.toInt().toString()
                                    else -> preset.adminFeeValue.toString()
                                }
                                if (title.isBlank()) title = preset.name.substringBefore(" (").trim()
                            },
                            onLongClick = {
                                editingPresetTarget = preset
                                showPresetManager = true
                            }
                        )
                        .testTag("tx_preset_chip_${preset.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Outlined.PhoneAndroid,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            text = labelText,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            maxLines = 1
                        )
                    }
                }
            }
            OutlinedButton(
                onClick = {
                    editingPresetTarget = null
                    showPresetManager = true
                },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("tx_preset_manage_btn")
            ) {
                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Tambah / Kelola Preset", maxLines = 1)
            }
        }
    }

    // Embedded Built-in Calculator Amount Field
    CalculatorAmountField(
        expression = expression,
        onExpressionChange = { expression = it },
        label = "Nominal (Rp) • Kalkulator Bawaan",
        initiallyExpanded = true
    )

    OutlinedTextField(
        value = title,
        onValueChange = { title = it },
        label = { Text("Judul (opsional)") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("quick_tx_title")
    )

    // Date Picker row
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text("Tanggal Transaksi", style = MaterialTheme.typography.labelMedium)
        OutlinedButton(onClick = { showDatePicker = true }, modifier = Modifier.testTag("tx_date_picker_button")) {
            Icon(Icons.Outlined.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(formatDateOnly(occurredAt))
        }
    }

    Text(if (type == TransactionType.TRANSFER) "Rekening Asal" else "Rekening", style = MaterialTheme.typography.labelMedium)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        accounts.forEach { acc ->
            FilterChip(
                selected = accountId == acc.id,
                onClick = { accountId = acc.id },
                label = { Text(acc.name) }
            )
        }
    }

    if (type == TransactionType.TRANSFER) {
        Text("Rekening Tujuan", style = MaterialTheme.typography.labelMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            accounts.forEach { acc ->
                FilterChip(
                    selected = toAccountId == acc.id,
                    onClick = { toAccountId = acc.id },
                    label = { Text(acc.name) }
                )
            }
        }
        if (toAccountId == accountId && accounts.size > 1) {
            Text(
                text = "Rekening asal dan tujuan harus berbeda.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }
    } else if (filteredCats.isNotEmpty()) {
        Text("Kategori", style = MaterialTheme.typography.labelMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            filteredCats.forEach { cat ->
                FilterChip(
                    selected = categoryId == cat.id,
                    onClick = { categoryId = cat.id },
                    label = { Text(cat.name) }
                )
            }
        }
    }

    OutlinedTextField(
        value = note,
        onValueChange = { note = it },
        label = { Text("Catatan") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )

    // Optional Receipt Scan & Photo Attachment (ML Kit On-Device OCR)
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Outlined.ReceiptLong, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                Text("Scan / Foto Struk (opsional)", style = MaterialTheme.typography.labelLarge)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                        if (granted) {
                            val (uri, _) = ReceiptScanner.createTempCameraCaptureUri(context)
                            pendingCameraUri = uri
                            takePictureLauncher.launch(uri)
                        } else {
                            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                        }
                    },
                    enabled = !isScanningReceipt,
                    modifier = Modifier.weight(1f).testTag("tx_scan_camera_btn")
                ) {
                    Icon(Icons.Outlined.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Kamera")
                }
                OutlinedButton(
                    onClick = {
                        galleryPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    enabled = !isScanningReceipt,
                    modifier = Modifier.weight(1f).testTag("tx_scan_gallery_btn")
                ) {
                    Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Galeri")
                }
            }
            if (isScanningReceipt) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Text("Membaca teks struk...", style = MaterialTheme.typography.bodySmall)
                }
            }
            receiptScanMessage?.let { msg ->
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            if (receiptPath.isNotBlank()) {
                var thumb by remember(receiptPath) { mutableStateOf<android.graphics.Bitmap?>(null) }
                androidx.compose.runtime.LaunchedEffect(receiptPath) {
                    thumb = withContext(Dispatchers.IO) {
                        val f = File(receiptPath)
                        if (f.exists()) {
                            val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
                            BitmapFactory.decodeFile(f.absolutePath, opts)
                        } else null
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (thumb != null) {
                        Image(
                            bitmap = thumb!!.asImageBitmap(),
                            contentDescription = "Lampiran foto struk",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { showFullReceipt = true }
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Foto struk terlampir", style = MaterialTheme.typography.labelMedium)
                        Text(
                            "Ketuk gambar untuk memperbesar",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(onClick = { receiptPath = ""; receiptScanMessage = null }) {
                        Icon(Icons.Outlined.Close, contentDescription = "Hapus lampiran", modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }

    if (showFullReceipt && receiptPath.isNotBlank()) {
        val fullBmp = remember(receiptPath) {
            val f = File(receiptPath)
            if (f.exists()) BitmapFactory.decodeFile(f.absolutePath) else null
        }
        AlertDialog(
            onDismissRequest = { showFullReceipt = false },
            title = { Text("Lampiran Struk") },
            text = {
                if (fullBmp != null) {
                    Image(
                        bitmap = fullBmp.asImageBitmap(),
                        contentDescription = "Preview struk penuh",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 420.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                } else {
                    Text("File struk tidak ditemukan.")
                }
            },
            confirmButton = {
                TextButton(onClick = { showFullReceipt = false }) { Text("Tutup") }
            }
        )
    }

    val amount = MoneyExpressionEvaluator.evaluate(expression) ?: 0L
    val parsedRate = if (adminFeeType == "PERCENT") {
        adminFeeInput.replace(',', '.').toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    } else 0.0
    val computedAdminFee = if (type == TransactionType.TRANSFER && amount > 0L) {
        if (adminFeeType == "PERCENT") {
            (amount * (parsedRate / 100.0)).roundToLong().coerceIn(0L, amount)
        } else {
            (adminFeeInput.filter(Char::isDigit).toLongOrNull() ?: 0L).coerceIn(0L, amount)
        }
    } else 0L
    val netReceived = (amount - computedAdminFee).coerceAtLeast(0L)

    if (type == TransactionType.TRANSFER) {
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Biaya Admin / ADM (opsional)",
                    style = MaterialTheme.typography.labelMedium
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = adminFeeType == "FIXED",
                        onClick = {
                            if (adminFeeType != "FIXED") {
                                adminFeeType = "FIXED"
                                adminFeeInput = if (computedAdminFee > 0L) computedAdminFee.toString() else ""
                            }
                        },
                        label = { Text("Nominal (Rp)") },
                        modifier = Modifier.testTag("tx_fee_type_fixed")
                    )
                    FilterChip(
                        selected = adminFeeType == "PERCENT",
                        onClick = {
                            if (adminFeeType != "PERCENT") {
                                adminFeeType = "PERCENT"
                                adminFeeInput = ""
                            }
                        },
                        label = { Text("Persentase (%)") },
                        modifier = Modifier.testTag("tx_fee_type_percent")
                    )
                }
                OutlinedTextField(
                    value = adminFeeInput,
                    onValueChange = { raw ->
                        adminFeeInput = if (adminFeeType == "PERCENT") {
                            raw.filter { it.isDigit() || it == '.' || it == ',' }
                        } else {
                            raw.filter(Char::isDigit)
                        }
                    },
                    label = {
                        Text(if (adminFeeType == "PERCENT") "Persentase Admin (%)" else "Nominal Admin (Rp)")
                    },
                    placeholder = {
                        Text(if (adminFeeType == "PERCENT") "mis. 0.7" else "mis. 70")
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (adminFeeType == "PERCENT") KeyboardType.Decimal else KeyboardType.Number
                    ),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("tx_admin_fee_input")
                )
                if (amount > 0L) {
                    Text(
                        text = "Keluar: ${formatRupiah(amount)} | Admin: ${formatRupiah(computedAdminFee)} | Masuk: ${formatRupiah(netReceived)}",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.testTag("tx_admin_fee_preview")
                    )
                }
            }
        }
    }

    val validTransfer = type != TransactionType.TRANSFER || (toAccountId != 0L && toAccountId != accountId)

    Button(
        onClick = {
            vm.saveTransaction(
                id = editing?.id ?: 0L,
                type = type,
                transferLabel = if (type == TransactionType.TRANSFER) transferLabel else TransferLabel.NORMAL,
                amount = amount,
                accountId = accountId,
                toAccountId = if (type == TransactionType.TRANSFER) toAccountId else null,
                categoryId = if (type == TransactionType.TRANSFER) null else categoryId,
                title = title,
                note = note,
                occurredAt = occurredAt,
                adminFeeAmount = computedAdminFee,
                adminFeeType = adminFeeType,
                adminFeeRate = parsedRate,
                receiptPath = receiptPath
            )
            onDone()
        },
        enabled = amount > 0L && accountId != 0L && validTransfer,
        modifier = Modifier.fillMaxWidth().testTag("quick_tx_save")
    ) {
        Text(if (editing == null) "Simpan Transaksi" else "Perbarui Transaksi")
    }

    if (editing != null) {
        OutlinedButton(
            onClick = { showDeleteConfirm = true },
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
            modifier = Modifier.fillMaxWidth().testTag("edit_tx_delete_button")
        ) {
            Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Hapus Transaksi")
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = occurredAt)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { occurredAt = it }
                    showDatePicker = false
                }) { Text("Pilih") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Batal") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showDeleteConfirm && editing != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Hapus transaksi?") },
            text = { Text("Saldo rekening terkait akan otomatis dihitung ulang setelah transaksi ini dihapus.") },
            confirmButton = {
                Button(
                    onClick = {
                        vm.deleteTransaction(editing.id)
                        showDeleteConfirm = false
                        onDone()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Hapus") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Batal") }
            }
        )
    }

    if (showPresetManager) {
        TransferPresetManagerDialog(
            presets = state.finance.transferPresets,
            accounts = accounts,
            initialEditing = editingPresetTarget,
            onSave = { vm.saveTransferPreset(it) },
            onDelete = { vm.deleteTransferPreset(it) },
            onDismiss = {
                showPresetManager = false
                editingPresetTarget = null
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PulsaForm(state: MainUiState, vm: LifeLedgerViewModel, onDone: () -> Unit) {
    val accounts = state.finance.accounts
    val businessAccounts = remember(accounts) {
        accounts.filter { it.type == AccountType.BISNIS }.ifEmpty { accounts }
    }
    val defaultBizId = remember(businessAccounts) {
        businessAccounts.firstOrNull {
            it.name.contains("agen", true) || it.name.contains("pulsa", true) || it.name.contains("server", true)
        }?.id ?: businessAccounts.firstOrNull()?.id
    }
    val defaultReceiveId = remember(accounts) {
        accounts.firstOrNull {
            it.type == AccountType.PRIBADI && (it.name.contains("tunai", true) || it.name.contains("cash", true))
        }?.id ?: accounts.firstOrNull { it.type == AccountType.PRIBADI }?.id ?: accounts.firstOrNull()?.id
    }

    var externalId by remember { mutableStateOf("") }
    var product by remember { mutableStateOf("") }
    var provider by remember { mutableStateOf("Telkomsel") }
    var nominal by remember { mutableStateOf("") }
    var customerId by remember { mutableStateOf("") }
    var buyerName by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var priceText by remember { mutableStateOf("") }
    var costText by remember { mutableStateOf("") }
    var payment by remember { mutableStateOf("Tunai") }
    var status by remember { mutableStateOf("Sukses") }
    var paymentStatus by remember { mutableStateOf("LUNAS") } // LUNAS or KASBON
    var sourceAccountId by remember(defaultBizId) { mutableStateOf(defaultBizId) }
    var receiveAccountId by remember(defaultReceiveId) { mutableStateOf(defaultReceiveId) }
    val isKasbon = paymentStatus == "KASBON"

    OutlinedTextField(value = externalId, onValueChange = { externalId = it }, label = { Text("ID Transaksi (opsional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    OutlinedTextField(value = product, onValueChange = { product = it }, label = { Text("Produk (mis. Telkomsel Data 15GB)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(value = provider, onValueChange = { provider = it }, label = { Text("Provider") }, singleLine = true, modifier = Modifier.weight(1f))
        OutlinedTextField(value = nominal, onValueChange = { nominal = it }, label = { Text("Nominal") }, singleLine = true, modifier = Modifier.weight(1f))
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("NO. HP") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, modifier = Modifier.weight(1f))
        OutlinedTextField(value = customerId, onValueChange = { customerId = it }, label = { Text("ID Plgn") }, singleLine = true, modifier = Modifier.weight(1f))
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(value = priceText, onValueChange = { priceText = it.filter(Char::isDigit) }, label = { Text("Harga Jual (Rp)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
        OutlinedTextField(value = costText, onValueChange = { costText = it.filter(Char::isDigit) }, label = { Text("Modal (opsional)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
    }

    Text("Status Transaksi Agen", style = MaterialTheme.typography.labelMedium)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf("Sukses", "Pending", "Gagal").forEach { st ->
            FilterChip(selected = status == st, onClick = { status = st }, label = { Text(st) })
        }
    }

    if (businessAccounts.isNotEmpty()) {
        Text("Potong Modal dari Rekening Bisnis", style = MaterialTheme.typography.labelMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            businessAccounts.forEach { acc ->
                FilterChip(
                    selected = sourceAccountId == acc.id,
                    onClick = { sourceAccountId = acc.id },
                    label = { Text(acc.name) }
                )
            }
        }
    }

    Text("Status Pembayaran Pembeli", style = MaterialTheme.typography.labelMedium)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        FilterChip(
            selected = !isKasbon,
            onClick = { paymentStatus = "LUNAS" },
            label = { Text("Lunas") },
            modifier = Modifier.testTag("pulsa_pay_status_lunas")
        )
        FilterChip(
            selected = isKasbon,
            onClick = { paymentStatus = "KASBON" },
            label = { Text("Kasbon / Belum Lunas") },
            modifier = Modifier.testTag("pulsa_pay_status_kasbon")
        )
    }

    if (isKasbon) {
        OutlinedTextField(
            value = buyerName,
            onValueChange = { buyerName = it },
            label = { Text("Nama Pembeli (opsional)") },
            placeholder = { Text("Otomatis masuk ke Piutang") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("pulsa_buyer_name_input")
        )
        Text(
            "Saat disimpan dengan status Sukses, modal otomatis terpotong dari rekening Bisnis dan harga jual otomatis tercatat di tab Hutang/Piutang (Piutang).",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    } else {
        Text("Metode Pembayaran & Rekening Penerima", style = MaterialTheme.typography.labelMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Tunai", "QRIS", "Transfer").forEach { m ->
                FilterChip(selected = payment == m, onClick = { payment = m }, label = { Text(m) })
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            accounts.forEach { acc ->
                FilterChip(
                    selected = receiveAccountId == acc.id,
                    onClick = { receiveAccountId = acc.id },
                    label = { Text(acc.name) }
                )
            }
        }
    }

    val price = priceText.toLongOrNull() ?: 0L
    Button(
        onClick = {
            vm.savePulsa(
                externalId = externalId,
                product = product,
                provider = provider,
                nominal = nominal,
                customerId = customerId,
                phoneNumber = phone,
                price = price,
                costPrice = costText.toLongOrNull(),
                paymentMethod = if (isKasbon) "Kasbon" else payment,
                status = status,
                accountId = sourceAccountId,
                buyerName = buyerName,
                paymentStatus = paymentStatus,
                receiveAccountId = if (isKasbon) null else receiveAccountId
            )
            onDone()
        },
        enabled = product.isNotBlank() && price > 0L,
        modifier = Modifier.fillMaxWidth().testTag("pulsa_save_btn")
    ) { Text("Simpan Transaksi Pulsa") }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DebtForm(state: MainUiState, vm: LifeLedgerViewModel, onDone: () -> Unit) {
    var direction by remember { mutableStateOf(DebtDirection.PIUTANG) }
    var person by remember { mutableStateOf("") }
    var phoneRaw by remember { mutableStateOf("") }
    var amountExpr by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    val accId = state.finance.accounts.firstOrNull()?.id
    val sanitizedPhone = remember(phoneRaw) { sanitizeIndonesianPhone(phoneRaw) }

    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        DebtDirection.entries.forEach { d ->
            FilterChip(selected = direction == d, onClick = { direction = d }, label = { Text(d.label) })
        }
    }
    OutlinedTextField(value = person, onValueChange = { person = it }, label = { Text("Nama orang / pihak") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    if (direction == DebtDirection.PIUTANG) {
        OutlinedTextField(
            value = phoneRaw,
            onValueChange = { phoneRaw = it },
            label = { Text("Nomor HP / WhatsApp (opsional)") },
            placeholder = { Text("mis. +62 895-1343-1107") },
            supportingText = if (phoneRaw.isNotBlank() && sanitizedPhone.isNotBlank()) {
                { Text("Format tersimpan: $sanitizedPhone") }
            } else null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("debt_phone_input")
        )
    }
    CalculatorAmountField(expression = amountExpr, onExpressionChange = { amountExpr = it }, label = "Jumlah (Rp)", initiallyExpanded = false)
    OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Catatan") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    val amount = MoneyExpressionEvaluator.evaluate(amountExpr) ?: 0L
    Button(
        onClick = {
            vm.saveDebt(
                direction = direction,
                personName = person,
                principalAmount = amount,
                note = note,
                accountId = accId,
                phoneNumber = if (direction == DebtDirection.PIUTANG) sanitizedPhone else ""
            )
            onDone()
        },
        enabled = person.isNotBlank() && amount > 0L,
        modifier = Modifier.fillMaxWidth()
    ) { Text("Simpan Catatan") }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InvestmentForm(state: MainUiState, vm: LifeLedgerViewModel, onDone: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(AssetType.REKSADANA) }
    var unitsText by remember { mutableStateOf("1") }
    var totalModalText by remember { mutableStateOf("") }
    var currentText by remember { mutableStateOf("") }
    val accId = state.finance.accounts.firstOrNull { it.type == AccountType.INVESTASI }?.id

    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nama aset") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        AssetType.entries.forEach { t ->
            FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t.label) })
        }
    }
    OutlinedTextField(value = unitsText, onValueChange = { unitsText = it }, label = { Text("Jumlah unit / gram") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(value = totalModalText, onValueChange = { totalModalText = it.filter(Char::isDigit) }, label = { Text("Total Modal Beli") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
        OutlinedTextField(value = currentText, onValueChange = { currentText = it.filter(Char::isDigit) }, label = { Text("Harga kini / unit") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
    }
    val units = unitsText.replace(',', '.').toDoubleOrNull() ?: 0.0
    val totalModal = totalModalText.toLongOrNull() ?: 0L
    val currentUnit = currentText.toLongOrNull()
    Button(
        onClick = {
            vm.saveInvestmentTotalModal(name, type, units, totalModal, currentUnit, accId, "")
            onDone()
        },
        enabled = name.isNotBlank() && units > 0.0 && totalModal > 0L,
        modifier = Modifier.fillMaxWidth()
    ) { Text("Simpan Investasi") }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MoodForm(vm: LifeLedgerViewModel, onDone: () -> Unit) {
    var level by remember { mutableStateOf(4) }
    var tags by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }

    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        (1..5).forEach { lvl ->
            val (emoji, label) = moodEmojiAndLabel(lvl)
            FilterChip(selected = level == lvl, onClick = { level = lvl }, label = { Text("$emoji $label") })
        }
    }
    OutlinedTextField(value = tags, onValueChange = { tags = it }, label = { Text("Tag (mis. Fokus, Tenang)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Catatan singkat") }, minLines = 2, modifier = Modifier.fillMaxWidth())
    Button(onClick = { vm.addMood(level, tags, note); onDone() }, modifier = Modifier.fillMaxWidth()) {
        Text("Simpan Mood")
    }
}

@Composable
private fun ActivityForm(vm: LifeLedgerViewModel, onDone: () -> Unit) {
    var title by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Produktif") }
    var duration by remember { mutableStateOf("30") }
    var note by remember { mutableStateOf("") }

    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Nama aktivitas") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Kategori") }, singleLine = true, modifier = Modifier.weight(1f))
        OutlinedTextField(value = duration, onValueChange = { duration = it.filter(Char::isDigit) }, label = { Text("Durasi (mnt)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
    }
    OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Catatan") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    Button(
        onClick = { vm.addActivity(title, category, duration.toIntOrNull() ?: 15, note); onDone() },
        enabled = title.isNotBlank(),
        modifier = Modifier.fillMaxWidth()
    ) { Text("Simpan Aktivitas") }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun ScheduleForm(vm: LifeLedgerViewModel, onDone: () -> Unit) {
    val context = LocalContext.current
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var priority by remember { mutableStateOf(SchedulePriority.SEDANG) }
    var selectedPresetHours by remember { mutableStateOf<Int?>(3) }
    var targetMillis by remember { mutableLongStateOf(System.currentTimeMillis() + 3 * 3_600_000L) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var reminderEnabled by remember { mutableStateOf(true) }
    var reminderMinutesBefore by remember { mutableIntStateOf(30) }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* graceful: scheduler still attempts or user can enable in system settings */ }

    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Judul jadwal") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("schedule_title_input"))
    OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Detail / deskripsi") }, singleLine = true, modifier = Modifier.fillMaxWidth())

    Text("Waktu Cepat", style = MaterialTheme.typography.labelMedium)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(1 to "+1 jam", 3 to "+3 jam", 24 to "Besok", 72 to "3 hari").forEach { (h, lbl) ->
            FilterChip(
                selected = selectedPresetHours == h,
                onClick = {
                    selectedPresetHours = h
                    targetMillis = System.currentTimeMillis() + h * 3_600_000L
                },
                label = { Text(lbl) }
            )
        }
    }

    Text("Tanggal & Jam Spesifik", style = MaterialTheme.typography.labelMedium)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        OutlinedButton(
            onClick = { showDatePicker = true },
            modifier = Modifier.weight(1f).testTag("schedule_date_picker_btn")
        ) {
            Icon(Icons.Outlined.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(formatDateOnly(targetMillis), maxLines = 1)
        }
        OutlinedButton(
            onClick = { showTimePicker = true },
            modifier = Modifier.weight(1f).testTag("schedule_time_picker_btn")
        ) {
            Icon(Icons.Outlined.AccessTime, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(formatTimeOnly(targetMillis), maxLines = 1)
        }
    }

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Outlined.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                    Text("Aktifkan Pengingat", style = MaterialTheme.typography.labelLarge)
                }
                Switch(
                    checked = reminderEnabled,
                    onCheckedChange = { checked ->
                        reminderEnabled = checked
                        if (checked && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
                            if (!granted) notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    },
                    modifier = Modifier.testTag("schedule_reminder_switch")
                )
            }
            if (reminderEnabled) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(
                        0 to "Tepat Waktu",
                        10 to "10 menit sblm",
                        30 to "30 menit sblm",
                        60 to "1 jam sblm"
                    ).forEach { (mins, label) ->
                        FilterChip(
                            selected = reminderMinutesBefore == mins,
                            onClick = { reminderMinutesBefore = mins },
                            label = { Text(label) }
                        )
                    }
                }
            }
        }
    }

    Text("Prioritas", style = MaterialTheme.typography.labelMedium)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        SchedulePriority.entries.forEach { p ->
            FilterChip(selected = priority == p, onClick = { priority = p }, label = { Text(p.label) })
        }
    }
    Button(
        onClick = {
            vm.addSchedule(
                title = title,
                description = description,
                startTimeMillis = targetMillis,
                priority = priority,
                reminderMinutesBefore = if (reminderEnabled) reminderMinutesBefore else null
            )
            onDone()
        },
        enabled = title.isNotBlank(),
        modifier = Modifier.fillMaxWidth().testTag("schedule_save_btn")
    ) { Text("Simpan Jadwal") }

    if (showDatePicker) {
        val initialUtcMillis = remember(targetMillis) {
            val localCal = Calendar.getInstance().apply { timeInMillis = targetMillis }
            Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                clear()
                set(localCal.get(Calendar.YEAR), localCal.get(Calendar.MONTH), localCal.get(Calendar.DAY_OF_MONTH))
            }.timeInMillis
        }
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialUtcMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { utcMillis ->
                        val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = utcMillis }
                        val localCal = Calendar.getInstance().apply {
                            timeInMillis = targetMillis
                            set(Calendar.YEAR, utcCal.get(Calendar.YEAR))
                            set(Calendar.MONTH, utcCal.get(Calendar.MONTH))
                            set(Calendar.DAY_OF_MONTH, utcCal.get(Calendar.DAY_OF_MONTH))
                        }
                        targetMillis = localCal.timeInMillis
                        selectedPresetHours = null
                    }
                    showDatePicker = false
                }) { Text("Pilih") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Batal") }
            }
        ) { DatePicker(state = datePickerState) }
    }

    if (showTimePicker) {
        val initCal = remember(targetMillis) { Calendar.getInstance().apply { timeInMillis = targetMillis } }
        val timeState = rememberTimePickerState(
            initialHour = initCal.get(Calendar.HOUR_OF_DAY),
            initialMinute = initCal.get(Calendar.MINUTE),
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text("Pilih Jam Jadwal") },
            text = { TimePicker(state = timeState) },
            confirmButton = {
                TextButton(onClick = {
                    val localCal = Calendar.getInstance().apply {
                        timeInMillis = targetMillis
                        set(Calendar.HOUR_OF_DAY, timeState.hour)
                        set(Calendar.MINUTE, timeState.minute)
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                    }
                    targetMillis = localCal.timeInMillis
                    selectedPresetHours = null
                    showTimePicker = false
                }) { Text("Pilih") }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) { Text("Batal") }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HabitForm(vm: LifeLedgerViewModel, onDone: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var period by remember { mutableStateOf(HabitTargetPeriod.DAILY) }
    var targetCountText by remember { mutableStateOf("1") }
    val targetCount = (targetCountText.toIntOrNull() ?: 1).coerceAtLeast(1)

    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nama kebiasaan") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("habit_name_input"))
    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Deskripsi singkat") }, singleLine = true, modifier = Modifier.fillMaxWidth())

    Text("Periode Target", style = MaterialTheme.typography.labelMedium)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        HabitTargetPeriod.entries.forEach { p ->
            FilterChip(
                selected = period == p,
                onClick = {
                    period = p
                    if (p == HabitTargetPeriod.WEEKLY && targetCountText == "1") targetCountText = "3"
                    if (p == HabitTargetPeriod.MONTHLY && targetCountText == "1") targetCountText = "2"
                },
                label = { Text(p.label) },
                modifier = Modifier.testTag("habit_period_${p.name.lowercase()}")
            )
        }
    }

    OutlinedTextField(
        value = targetCountText,
        onValueChange = { targetCountText = it.filter(Char::isDigit) },
        label = { Text("Target Frekuensi (kali per ${period.unitLabel})") },
        placeholder = { Text("mis. 8") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("habit_target_count_input")
    )

    Button(
        onClick = {
            vm.addHabit(
                name = name,
                description = desc,
                iconName = "calm",
                colorHex = "#3D6B57",
                targetPerWeek = if (period == HabitTargetPeriod.WEEKLY) targetCount.coerceIn(1, 7) else 7,
                targetPeriod = period.name,
                targetCount = targetCount
            )
            onDone()
        },
        enabled = name.isNotBlank() && targetCount >= 1,
        modifier = Modifier.fillMaxWidth().testTag("habit_save_btn")
    ) { Text("Simpan Kebiasaan") }
}
