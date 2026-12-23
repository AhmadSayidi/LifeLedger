package com.example.ui.finance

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
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.model.AccountType
import com.example.core.model.DebtDirection
import com.example.core.util.formatDateOnly
import com.example.core.util.formatDateTime
import com.example.core.util.formatRupiah
import com.example.core.util.formatSignedRupiah
import com.example.core.util.sanitizeIndonesianPhone
import com.example.data.local.entity.AccountEntity
import com.example.data.local.entity.DebtEntity
import com.example.data.local.entity.PulsaTransactionEntity
import com.example.ui.theme.LocalSemanticColors
import java.util.Calendar
import java.util.TimeZone

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EditPulsaSheet(
    item: PulsaTransactionEntity,
    accounts: List<AccountEntity>,
    onSave: (updated: PulsaTransactionEntity, refundAccountId: Long?) -> Unit,
    onDismiss: () -> Unit
) {
    val semantic = LocalSemanticColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val businessAccounts = accounts.filter { it.type == AccountType.BISNIS }.ifEmpty { accounts }

    var product by remember(item.id) { mutableStateOf(item.product) }
    var provider by remember(item.id) { mutableStateOf(item.provider) }
    var nominal by remember(item.id) { mutableStateOf(item.nominal) }
    var phoneNumber by remember(item.id) { mutableStateOf(item.phoneNumber) }
    var customerId by remember(item.id) { mutableStateOf(item.customerId) }
    var costText by remember(item.id) { mutableStateOf(item.costPrice?.toString().orEmpty()) }
    var priceText by remember(item.id) { mutableStateOf(item.price.toString()) }
    var paymentMethod by remember(item.id) { mutableStateOf(item.paymentMethod) }
    var paymentStatus by remember(item.id) { mutableStateOf(item.paymentStatus.ifBlank { "LUNAS" }) }
    var buyerName by remember(item.id) { mutableStateOf(item.buyerName) }
    var status by remember(item.id) { mutableStateOf(item.status) }
    var note by remember(item.id) { mutableStateOf(item.note) }
    var txDateMillis by remember(item.id) { mutableLongStateOf(item.transactionDate) }
    var selectedAccountId by remember(item.id) {
        mutableStateOf(item.accountId ?: businessAccounts.firstOrNull()?.id)
    }
    var receiveAccountId by remember(item.id) {
        mutableStateOf(
            item.receiveAccountId
                ?: accounts.firstOrNull { it.type == AccountType.PRIBADI }?.id
                ?: accounts.firstOrNull()?.id
        )
    }
    var showDatePicker by remember { mutableStateOf(false) }

    val sellPrice = priceText.toLongOrNull() ?: 0L
    val costPrice = costText.toLongOrNull()
    val estimatedProfit = if (costPrice != null) sellPrice - costPrice else null
    val isFailed = status.equals("Gagal", ignoreCase = true)
    val isKasbon = paymentStatus.equals("KASBON", ignoreCase = true)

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
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Edit Detail Transaksi Pulsa", style = MaterialTheme.typography.titleLarge)
            Text(
                text = "ID: ${item.externalId}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = product,
                onValueChange = { product = it },
                label = { Text("Nama Produk") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("edit_pulsa_product")
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = provider,
                    onValueChange = { provider = it },
                    label = { Text("Provider") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = nominal,
                    onValueChange = { nominal = it },
                    label = { Text("Nominal") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = phoneNumber,
                    onValueChange = { phoneNumber = it },
                    label = { Text("NO. HP") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = customerId,
                    onValueChange = { customerId = it },
                    label = { Text("ID Pelanggan") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = costText,
                    onValueChange = { costText = it.filter(Char::isDigit) },
                    label = { Text("Harga Modal (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("edit_pulsa_cost")
                )
                OutlinedTextField(
                    value = priceText,
                    onValueChange = { priceText = it.filter(Char::isDigit) },
                    label = { Text("Harga Jual (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("edit_pulsa_price")
                )
            }

            if (estimatedProfit != null) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = if (estimatedProfit >= 0L) semantic.incomeContainer else semantic.expenseContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Estimasi Laba Bersih: ${formatSignedRupiah(estimatedProfit)}",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = if (estimatedProfit >= 0L) semantic.income else semantic.expense,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            Text("Status Transaksi", style = MaterialTheme.typography.labelMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("Sukses", "Pending", "Gagal").forEach { st ->
                    FilterChip(
                        selected = status.equals(st, ignoreCase = true),
                        onClick = { status = st },
                        label = { Text(st) }
                    )
                }
            }

            if (businessAccounts.isNotEmpty()) {
                val modalAmt = costPrice ?: sellPrice
                Text(
                    text = if (isFailed) {
                        "Rekening Bisnis penerima refund modal (${formatRupiah(modalAmt)}):"
                    } else {
                        "Rekening Bisnis sumber modal (${formatRupiah(modalAmt)}):"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isFailed) semantic.expense else MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    businessAccounts.forEach { acc ->
                        FilterChip(
                            selected = selectedAccountId == acc.id,
                            onClick = { selectedAccountId = acc.id },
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
                    label = { Text("Lunas") }
                )
                FilterChip(
                    selected = isKasbon,
                    onClick = { paymentStatus = "KASBON" },
                    label = { Text("Kasbon / Belum Lunas") }
                )
            }

            if (isKasbon) {
                OutlinedTextField(
                    value = buyerName,
                    onValueChange = { buyerName = it },
                    label = { Text("Nama Pembeli (opsional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("edit_pulsa_buyer_name")
                )
            } else {
                Text("Metode Pembayaran", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Tunai", "QRIS", "Transfer", "Saldo").forEach { method ->
                        FilterChip(
                            selected = paymentMethod.equals(method, ignoreCase = true),
                            onClick = { paymentMethod = method },
                            label = { Text(method) }
                        )
                    }
                }
                Text("Rekening Penerima Harga Jual", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    accounts.forEach { acc ->
                        FilterChip(
                            selected = receiveAccountId == acc.id,
                            onClick = { receiveAccountId = acc.id },
                            label = { Text(acc.name) }
                        )
                    }
                }
                OutlinedTextField(
                    value = paymentMethod,
                    onValueChange = { paymentMethod = it },
                    label = { Text("Keterangan Pembayaran (opsional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Tanggal Transaksi", style = MaterialTheme.typography.labelMedium)
                OutlinedButton(onClick = { showDatePicker = true }) {
                    Icon(Icons.Outlined.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(formatDateOnly(txDateMillis))
                }
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Catatan") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                    Text("Batal")
                }
                Button(
                    onClick = {
                        onSave(
                            item.copy(
                                product = product.trim(),
                                provider = provider.trim(),
                                nominal = nominal.trim(),
                                phoneNumber = phoneNumber.trim(),
                                customerId = customerId.trim(),
                                buyerName = buyerName.trim(),
                                paymentStatus = paymentStatus,
                                receiveAccountId = if (isKasbon) null else receiveAccountId,
                                costPrice = costPrice,
                                price = sellPrice,
                                paymentMethod = if (isKasbon) "Kasbon" else paymentMethod.trim().ifEmpty { "Tunai" },
                                status = status,
                                transactionDate = txDateMillis,
                                rawDateText = formatDateTime(txDateMillis),
                                note = note.trim(),
                                accountId = selectedAccountId
                            ),
                            selectedAccountId
                        )
                    },
                    enabled = product.isNotBlank() && sellPrice > 0L,
                    modifier = Modifier.weight(1f).testTag("edit_pulsa_save")
                ) {
                    Text("Simpan Perubahan")
                }
            }
        }
    }

    if (showDatePicker) {
        val dateState = rememberDatePickerState(initialSelectedDateMillis = toUtcDateMillis(txDateMillis))
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    dateState.selectedDateMillis?.let { utc ->
                        txDateMillis = mergeUtcDateIntoLocalMillis(utc, txDateMillis)
                    }
                    showDatePicker = false
                }) { Text("Pilih") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Batal") }
            }
        ) { DatePicker(state = dateState) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditDebtDialog(
    debt: DebtEntity,
    onSave: (
        personName: String,
        principalAmount: Long,
        createdAt: Long,
        dueDate: Long?,
        note: String,
        phoneNumber: String
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val isPiutang = debt.direction == DebtDirection.PIUTANG
    var personName by remember(debt.id) { mutableStateOf(debt.personName) }
    var principalText by remember(debt.id) { mutableStateOf(debt.principalAmount.toString()) }
    var borrowedAt by remember(debt.id) { mutableLongStateOf(debt.createdAt) }
    var dueDate by remember(debt.id) { mutableStateOf(debt.dueDate) }
    var note by remember(debt.id) { mutableStateOf(debt.note) }
    var phoneRaw by remember(debt.id) { mutableStateOf(debt.phoneNumber) }

    var showBorrowedPicker by remember { mutableStateOf(false) }
    var showDuePicker by remember { mutableStateOf(false) }

    val principal = principalText.toLongOrNull() ?: 0L
    val sanitizedPhone = remember(phoneRaw) { sanitizeIndonesianPhone(phoneRaw) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit ${debt.direction.label}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = personName,
                    onValueChange = { personName = it },
                    label = { Text("Nama Orang / Pihak") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("edit_debt_person")
                )
                OutlinedTextField(
                    value = principalText,
                    onValueChange = { principalText = it.filter(Char::isDigit) },
                    label = { Text("Nominal Pokok (Rp)") },
                    supportingText = if (debt.paidAmount > 0L) {
                        { Text("Sudah terbayar: ${formatRupiah(debt.paidAmount)}") }
                    } else null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("edit_debt_principal")
                )
                if (isPiutang) {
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
                        modifier = Modifier.fillMaxWidth().testTag("edit_debt_phone")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Tanggal Pinjam", style = MaterialTheme.typography.labelMedium)
                    OutlinedButton(onClick = { showBorrowedPicker = true }) {
                        Icon(Icons.Outlined.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(formatDateOnly(borrowedAt))
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Jatuh Tempo", style = MaterialTheme.typography.labelMedium)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(onClick = { showDuePicker = true }) {
                            Text(dueDate?.let { formatDateOnly(it) } ?: "Atur Tempo")
                        }
                        if (dueDate != null) {
                            IconButton(onClick = { dueDate = null }) {
                                Icon(Icons.Outlined.Clear, contentDescription = "Hapus jatuh tempo", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Catatan / Keterangan") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("edit_debt_note")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        personName.trim(),
                        principal,
                        borrowedAt,
                        dueDate,
                        note.trim(),
                        if (isPiutang) sanitizedPhone else ""
                    )
                },
                enabled = personName.isNotBlank() && principal > 0L,
                modifier = Modifier.testTag("edit_debt_save")
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )

    if (showBorrowedPicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = toUtcDateMillis(borrowedAt))
        DatePickerDialog(
            onDismissRequest = { showBorrowedPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { utc ->
                        borrowedAt = mergeUtcDateIntoLocalMillis(utc, borrowedAt)
                    }
                    showBorrowedPicker = false
                }) { Text("Pilih") }
            },
            dismissButton = {
                TextButton(onClick = { showBorrowedPicker = false }) { Text("Batal") }
            }
        ) { DatePicker(state = state) }
    }

    if (showDuePicker) {
        val initMillis = dueDate ?: System.currentTimeMillis()
        val state = rememberDatePickerState(initialSelectedDateMillis = toUtcDateMillis(initMillis))
        DatePickerDialog(
            onDismissRequest = { showDuePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { utc ->
                        dueDate = mergeUtcDateIntoLocalMillis(utc, initMillis)
                    }
                    showDuePicker = false
                }) { Text("Pilih") }
            },
            dismissButton = {
                TextButton(onClick = { showDuePicker = false }) { Text("Batal") }
            }
        ) { DatePicker(state = state) }
    }
}

private fun toUtcDateMillis(localMillis: Long): Long {
    val localCal = Calendar.getInstance().apply { timeInMillis = localMillis }
    return Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        clear()
        set(localCal.get(Calendar.YEAR), localCal.get(Calendar.MONTH), localCal.get(Calendar.DAY_OF_MONTH))
    }.timeInMillis
}

private fun mergeUtcDateIntoLocalMillis(utcMillis: Long, existingLocalMillis: Long): Long {
    val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = utcMillis }
    return Calendar.getInstance().apply {
        timeInMillis = existingLocalMillis
        set(Calendar.YEAR, utcCal.get(Calendar.YEAR))
        set(Calendar.MONTH, utcCal.get(Calendar.MONTH))
        set(Calendar.DAY_OF_MONTH, utcCal.get(Calendar.DAY_OF_MONTH))
    }.timeInMillis
}
