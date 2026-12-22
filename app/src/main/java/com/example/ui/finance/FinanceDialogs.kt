package com.example.ui.finance

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.model.AccountType
import com.example.core.model.AssetType
import com.example.core.model.DebtDirection
import com.example.core.util.formatRupiah
import com.example.core.util.formatSignedRupiah
import com.example.data.local.entity.AccountEntity
import com.example.data.local.entity.DebtEntity
import com.example.data.local.entity.InvestmentEntity
import com.example.data.local.entity.PulsaTransactionEntity
import com.example.ui.theme.LocalSemanticColors
import kotlin.math.roundToLong

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PulsaStatusDialog(
    item: PulsaTransactionEntity,
    accounts: List<AccountEntity>,
    onConfirm: (newStatus: String, refundAccountId: Long?) -> Unit,
    onDismiss: () -> Unit
) {
    val semantic = LocalSemanticColors.current
    val businessAccounts = accounts.filter { it.type == AccountType.BISNIS }.ifEmpty { accounts }
    var selectedStatus by remember(item.id) { mutableStateOf(item.status) }
    var selectedAccountId by remember(item.id) {
        mutableStateOf(item.accountId ?: businessAccounts.firstOrNull()?.id)
    }
    val refundAmount = item.costPrice ?: item.price
    val willTriggerRefund = selectedStatus.equals("Gagal", ignoreCase = true) && !item.isRefunded
    val willReverseRefund = !selectedStatus.equals("Gagal", ignoreCase = true) && item.isRefunded

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ubah Status Pulsa") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "${item.product} ${item.nominal} (${item.externalId})",
                    style = MaterialTheme.typography.titleSmall
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Sukses", "Pending", "Gagal").forEach { st ->
                        FilterChip(
                            selected = selectedStatus.equals(st, ignoreCase = true),
                            onClick = { selectedStatus = st },
                            modifier = Modifier.testTag("pulsa_status_option_${st.lowercase()}"),
                            label = { Text(st) }
                        )
                    }
                }
                if (willTriggerRefund) {
                    Text(
                        text = "Transaksi Gagal akan otomatis me-refund modal ${formatRupiah(refundAmount)} sebagai pemasukan ke rekening Bisnis berikut:",
                        style = MaterialTheme.typography.bodySmall,
                        color = semantic.expense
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
                } else if (willReverseRefund) {
                    Text(
                        text = "Catatan: transaksi refund sebelumnya akan dibatalkan otomatis agar saldo Bisnis tetap akurat.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else if (selectedStatus.equals("Sukses", ignoreCase = true)) {
                    Text(
                        text = "Transaksi Sukses masuk dalam perhitungan Omzet Sukses & Estimasi Laba.",
                        style = MaterialTheme.typography.bodySmall,
                        color = semantic.income
                    )
                } else {
                    Text(
                        text = "Transaksi Pending tidak dihitung ke Omzet Sukses sampai status berubah.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(selectedStatus, if (selectedStatus.equals("Gagal", ignoreCase = true)) selectedAccountId else null) },
                modifier = Modifier.testTag("pulsa_status_confirm")
            ) {
                Text("Simpan Status")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddInvestmentDialog(
    accounts: List<AccountEntity>,
    onAdd: (name: String, type: AssetType, units: Double, totalModal: Long, currentUnitPrice: Long?, accountId: Long?) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(AssetType.REKSADANA) }
    var unitsText by remember { mutableStateOf("1") }
    var totalModalText by remember { mutableStateOf("") }
    var currentPriceText by remember { mutableStateOf("") }
    val invAccountId = accounts.firstOrNull { it.type == AccountType.INVESTASI }?.id

    val units = unitsText.replace(',', '.').toDoubleOrNull() ?: 0.0
    val totalModal = totalModalText.toLongOrNull() ?: 0L
    val currentUnit = currentPriceText.toLongOrNull()
    val avgUnitPrice = if (units > 0.0 && totalModal > 0L) (totalModal / units).roundToLong() else 0L

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tambah Aset Investasi") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama Aset (mis. BBCA, Emas Antam)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("inv_name_input")
                )
                Text("Kategori", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    AssetType.entries.forEach { t ->
                        FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t.label) })
                    }
                }
                OutlinedTextField(
                    value = unitsText,
                    onValueChange = { unitsText = it },
                    label = { Text("Jumlah Unit / Lot / Gram") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("inv_units_input")
                )
                OutlinedTextField(
                    value = totalModalText,
                    onValueChange = { totalModalText = it.filter(Char::isDigit) },
                    label = { Text("Total Modal Beli (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("inv_total_modal_input")
                )
                if (avgUnitPrice > 0L) {
                    Text(
                        text = "Modal rata-rata: ${formatRupiah(avgUnitPrice)} / unit",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedTextField(
                    value = currentPriceText,
                    onValueChange = { currentPriceText = it.filter(Char::isDigit) },
                    label = { Text("Harga Pasar / Unit (opsional)") },
                    placeholder = { Text("Default sama dengan modal") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("inv_current_price_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onAdd(name, type, units, totalModal, currentUnit, invAccountId) },
                enabled = name.isNotBlank() && units > 0.0 && totalModal > 0L,
                modifier = Modifier.testTag("inv_add_confirm")
            ) {
                Text("Simpan Aset")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@Composable
fun UpdateInvestmentPriceDialog(
    asset: InvestmentEntity,
    onUpdate: (newUnitPrice: Long) -> Unit,
    onDismiss: () -> Unit
) {
    val semantic = LocalSemanticColors.current
    var inputModePerUnit by remember(asset.id) { mutableStateOf(true) }
    var valueText by remember(asset.id) { mutableStateOf(asset.currentPrice.toString()) }

    val rawVal = valueText.toLongOrNull() ?: 0L
    val computedUnitPrice = if (inputModePerUnit) {
        rawVal
    } else if (asset.units > 0.0) {
        (rawVal.toDouble() / asset.units).roundToLong()
    } else 0L

    val totalModal = (asset.units * asset.averageBuyPrice).roundToLong()
    val newMarketValue = (asset.units * computedUnitPrice).roundToLong()
    val floatingPl = newMarketValue - totalModal
    val plPct = if (totalModal > 0L) (floatingPl.toDouble() / totalModal.toDouble()) * 100.0 else 0.0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Update Harga Terkini") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("${asset.assetName} (${asset.units} unit)", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = inputModePerUnit,
                        onClick = {
                            inputModePerUnit = true
                            valueText = computedUnitPrice.toString()
                        },
                        label = { Text("Per Unit") }
                    )
                    FilterChip(
                        selected = !inputModePerUnit,
                        onClick = {
                            inputModePerUnit = false
                            valueText = newMarketValue.toString()
                        },
                        label = { Text("Total Nilai") }
                    )
                }
                OutlinedTextField(
                    value = valueText,
                    onValueChange = { valueText = it.filter(Char::isDigit) },
                    label = { Text(if (inputModePerUnit) "Harga Pasar per Unit (Rp)" else "Total Nilai Sekarang (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("inv_update_price_input")
                )
                if (computedUnitPrice > 0L) {
                    Text(
                        text = "Nilai: ${formatRupiah(newMarketValue)} • P/L: ${formatSignedRupiah(floatingPl)} (${String.format("%.2f", plPct)}%)",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (floatingPl >= 0L) semantic.income else semantic.expense
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onUpdate(computedUnitPrice) },
                enabled = computedUnitPrice > 0L,
                modifier = Modifier.testTag("inv_update_price_confirm")
            ) {
                Text("Simpan Harga")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DebtPaymentDialog(
    debt: DebtEntity,
    accounts: List<AccountEntity>,
    isFullPayoff: Boolean,
    onConfirm: (amount: Long, accountId: Long?, note: String) -> Unit,
    onDismiss: () -> Unit
) {
    val remaining = (debt.principalAmount - debt.paidAmount).coerceAtLeast(0L)
    var amountText by remember(debt.id, isFullPayoff) {
        mutableStateOf(if (isFullPayoff) remaining.toString() else "")
    }
    var selectedAccountId by remember(debt.id) {
        mutableStateOf(debt.accountId ?: accounts.firstOrNull()?.id)
    }
    var note by remember(debt.id) { mutableStateOf("") }
    val amount = amountText.toLongOrNull() ?: 0L
    val isPiutang = debt.direction == DebtDirection.PIUTANG

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isFullPayoff) "Lunasi ${debt.direction.label}" else "Bayar Sebagian / Cicil") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "${debt.personName} • Sisa: ${formatRupiah(remaining)}",
                    style = MaterialTheme.typography.titleSmall
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter(Char::isDigit) },
                    label = { Text("Nominal Pembayaran (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    enabled = !isFullPayoff,
                    modifier = Modifier.fillMaxWidth().testTag("debt_payment_amount_input")
                )
                if (!isFullPayoff && amount > remaining) {
                    Text(
                        text = "Melebihi sisa; otomatis disesuaikan ke ${formatRupiah(remaining)}.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = if (isPiutang) "Uang masuk ke rekening:" else "Bayar dari rekening:",
                    style = MaterialTheme.typography.labelMedium
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    accounts.forEach { acc ->
                        FilterChip(
                            selected = selectedAccountId == acc.id,
                            onClick = { selectedAccountId = acc.id },
                            label = { Text(acc.name) }
                        )
                    }
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Catatan (opsional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(amount.coerceAtMost(remaining), selectedAccountId, note) },
                enabled = amount > 0L,
                modifier = Modifier.testTag("debt_payment_confirm")
            ) {
                Text(if (isFullPayoff) "Lunasi Sekarang" else "Simpan Cicilan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@Composable
fun DebtTopUpDialog(
    debt: DebtEntity,
    onConfirm: (extraAmount: Long, note: String) -> Unit,
    onDismiss: () -> Unit
) {
    var amountText by remember(debt.id) { mutableStateOf("") }
    var note by remember(debt.id) { mutableStateOf("") }
    val extra = amountText.toLongOrNull() ?: 0L

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tambah Nominal ${debt.direction.label}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "${debt.personName} • Pokok saat ini: ${formatRupiah(debt.principalAmount)}",
                    style = MaterialTheme.typography.titleSmall
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter(Char::isDigit) },
                    label = { Text("Nominal Tambahan (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("debt_topup_amount_input")
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Catatan tambahan (opsional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(extra, note) },
                enabled = extra > 0L,
                modifier = Modifier.testTag("debt_topup_confirm")
            ) {
                Text("Tambah Nominal")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}
