package com.example.ui.components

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoGraph
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Handshake
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Mood
import androidx.compose.material.icons.outlined.NorthEast
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.SouthWest
import androidx.compose.material.icons.outlined.SwapHoriz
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.model.AccountType
import com.example.core.model.AssetType
import com.example.core.model.CategoryKind
import com.example.core.model.DebtDirection
import com.example.core.model.SchedulePriority
import com.example.core.model.TransactionType
import com.example.core.model.TransferLabel
import com.example.core.util.MoneyExpressionEvaluator
import com.example.core.util.formatDateOnly
import com.example.core.util.moodEmojiAndLabel
import com.example.data.local.entity.TransactionEntity
import com.example.ui.state.LifeLedgerViewModel
import com.example.ui.state.MainUiState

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
    vm: LifeLedgerViewModel,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var mode by remember(initialMode, editingTransaction?.id) {
        mutableStateOf(if (editingTransaction != null) QuickAddMode.TRANSACTION else initialMode)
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
                    QuickActionTile("Bisnis Pulsa", "Catat manual sesuai 10 kolom Riwayat_Transaksi", Icons.Outlined.PhoneAndroid) { mode = QuickAddMode.PULSA }
                    QuickActionTile("Investasi", "Tambah aset reksadana, saham, emas, dll", Icons.Outlined.AutoGraph) { mode = QuickAddMode.INVESTMENT }
                    QuickActionTile("Hutang / Piutang", "Catat pinjaman atau tagihan tempo", Icons.Outlined.Handshake) { mode = QuickAddMode.DEBT }
                    QuickActionTile("Mood Hari Ini", "Pilih suasana hati & catatan singkat", Icons.Outlined.Mood) { mode = QuickAddMode.MOOD }
                    QuickActionTile("Log Aktivitas", "Catat kegiatan & durasi menit", Icons.Outlined.History) { mode = QuickAddMode.ACTIVITY }
                    QuickActionTile("Jadwal Baru", "Agenda & pengingat waktu", Icons.Outlined.CalendarToday) { mode = QuickAddMode.SCHEDULE }
                    QuickActionTile("Kebiasaan (Habit)", "Rutinitas harian dengan Streak & Freeze", Icons.Outlined.Repeat) { mode = QuickAddMode.HABIT }
                }
                QuickAddMode.TRANSACTION -> TransactionForm(
                    state = state,
                    editing = editingTransaction,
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

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun TransactionForm(
    state: MainUiState,
    editing: TransactionEntity?,
    vm: LifeLedgerViewModel,
    onDone: () -> Unit
) {
    val accounts = state.finance.accounts
    var type by remember(editing?.id) { mutableStateOf(editing?.type ?: TransactionType.PENGELUARAN) }
    var transferLabel by remember(editing?.id) { mutableStateOf(editing?.transferLabel ?: TransferLabel.NORMAL) }
    var title by remember(editing?.id) { mutableStateOf(editing?.title.orEmpty()) }
    var expression by remember(editing?.id) { mutableStateOf(editing?.amount?.toString().orEmpty()) }
    var note by remember(editing?.id) { mutableStateOf(editing?.note.orEmpty()) }
    var occurredAt by remember(editing?.id) { mutableLongStateOf(editing?.occurredAt ?: System.currentTimeMillis()) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    var accountId by remember(editing?.id) {
        mutableLongStateOf(editing?.accountId ?: accounts.firstOrNull()?.id ?: 0L)
    }
    var toAccountId by remember(editing?.id) {
        mutableLongStateOf(editing?.toAccountId ?: accounts.getOrNull(1)?.id ?: accounts.firstOrNull()?.id ?: 0L)
    }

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

    val amount = MoneyExpressionEvaluator.evaluate(expression) ?: 0L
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
                occurredAt = occurredAt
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
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PulsaForm(state: MainUiState, vm: LifeLedgerViewModel, onDone: () -> Unit) {
    var externalId by remember { mutableStateOf("") }
    var product by remember { mutableStateOf("") }
    var provider by remember { mutableStateOf("Telkomsel") }
    var nominal by remember { mutableStateOf("") }
    var customerId by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var priceText by remember { mutableStateOf("") }
    var costText by remember { mutableStateOf("") }
    var payment by remember { mutableStateOf("Tunai") }
    var status by remember { mutableStateOf("Sukses") }
    val businessAccountId = state.finance.accounts.firstOrNull { it.type == AccountType.BISNIS }?.id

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
    Text("Pembayaran & Status", style = MaterialTheme.typography.labelMedium)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf("Tunai", "QRIS", "Transfer").forEach { m ->
            FilterChip(selected = payment == m, onClick = { payment = m }, label = { Text(m) })
        }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf("Sukses", "Pending", "Gagal").forEach { st ->
            FilterChip(selected = status == st, onClick = { status = st }, label = { Text(st) })
        }
    }
    val price = priceText.toLongOrNull() ?: 0L
    Button(
        onClick = {
            vm.savePulsa(externalId, product, provider, nominal, customerId, phone, price, costText.toLongOrNull(), payment, status, businessAccountId)
            onDone()
        },
        enabled = product.isNotBlank() && price > 0L,
        modifier = Modifier.fillMaxWidth()
    ) { Text("Simpan Transaksi Pulsa") }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DebtForm(state: MainUiState, vm: LifeLedgerViewModel, onDone: () -> Unit) {
    var direction by remember { mutableStateOf(DebtDirection.PIUTANG) }
    var person by remember { mutableStateOf("") }
    var amountExpr by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    val accId = state.finance.accounts.firstOrNull()?.id

    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        DebtDirection.entries.forEach { d ->
            FilterChip(selected = direction == d, onClick = { direction = d }, label = { Text(d.label) })
        }
    }
    OutlinedTextField(value = person, onValueChange = { person = it }, label = { Text("Nama orang / pihak") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    CalculatorAmountField(expression = amountExpr, onExpressionChange = { amountExpr = it }, label = "Jumlah (Rp)", initiallyExpanded = false)
    OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Catatan") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    val amount = MoneyExpressionEvaluator.evaluate(amountExpr) ?: 0L
    Button(
        onClick = {
            vm.saveDebt(direction, person, amount, note, accId)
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ScheduleForm(vm: LifeLedgerViewModel, onDone: () -> Unit) {
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var priority by remember { mutableStateOf(SchedulePriority.SEDANG) }
    var hoursAhead by remember { mutableStateOf(3) }

    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Judul jadwal") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Detail / deskripsi") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    Text("Waktu (cepat)", style = MaterialTheme.typography.labelMedium)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(1 to "+1 jam", 3 to "+3 jam", 24 to "Besok", 72 to "3 hari").forEach { (h, lbl) ->
            FilterChip(selected = hoursAhead == h, onClick = { hoursAhead = h }, label = { Text(lbl) })
        }
    }
    Text("Prioritas", style = MaterialTheme.typography.labelMedium)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        SchedulePriority.entries.forEach { p ->
            FilterChip(selected = priority == p, onClick = { priority = p }, label = { Text(p.label) })
        }
    }
    Button(
        onClick = { vm.addSchedule(title, description, System.currentTimeMillis() + hoursAhead * 3_600_000L, priority); onDone() },
        enabled = title.isNotBlank(),
        modifier = Modifier.fillMaxWidth()
    ) { Text("Simpan Jadwal") }
}

@Composable
private fun HabitForm(vm: LifeLedgerViewModel, onDone: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var target by remember { mutableStateOf("7") }

    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nama kebiasaan") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Deskripsi singkat") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    OutlinedTextField(value = target, onValueChange = { target = it.filter(Char::isDigit) }, label = { Text("Target hari per minggu (1-7)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
    Button(
        onClick = { vm.addHabit(name, desc, "calm", "#3D6B57", target.toIntOrNull() ?: 7); onDone() },
        enabled = name.isNotBlank(),
        modifier = Modifier.fillMaxWidth()
    ) { Text("Simpan Kebiasaan") }
}
