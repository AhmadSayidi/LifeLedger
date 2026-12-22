package com.example.ui.finance

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.util.formatDateOnly
import com.example.core.util.formatRupiah
import com.example.ui.components.LedgerCard
import com.example.ui.theme.LocalSemanticColors
import com.example.ui.theme.MoneyMediumStyle
import java.util.Calendar
import kotlin.math.ceil

private enum class SavingCadence(val label: String, val daysPerCycle: Int) {
    DAILY("Per Hari", 1),
    WEEKLY("Per Minggu", 7)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WishlistCalculatorDialog(
    onCopied: () -> Unit,
    onDismiss: () -> Unit
) {
    val semantic = LocalSemanticColors.current
    val clipboard = LocalClipboardManager.current

    var itemName by remember { mutableStateOf("") }
    var targetPriceInput by remember { mutableStateOf("") }
    var currentSavedInput by remember { mutableStateOf("") }
    var savingPerCycleInput by remember { mutableStateOf("") }
    var cadence by remember { mutableStateOf(SavingCadence.DAILY) }

    val targetPrice = targetPriceInput.filter(Char::isDigit).toLongOrNull() ?: 0L
    val currentSaved = currentSavedInput.filter(Char::isDigit).toLongOrNull() ?: 0L
    val savingPerCycle = savingPerCycleInput.filter(Char::isDigit).toLongOrNull() ?: 0L
    val remainingNeeded = (targetPrice - currentSaved).coerceAtLeast(0L)

    val cyclesNeeded = if (remainingNeeded > 0L && savingPerCycle > 0L) {
        ceil(remainingNeeded.toDouble() / savingPerCycle.toDouble()).toInt()
    } else 0
    val daysNeeded = cyclesNeeded * cadence.daysPerCycle
    val estimatedDateMillis = remember(daysNeeded) {
        Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, daysNeeded)
        }.timeInMillis
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Kalkulator Target Beli Barang") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Simulasi ini tidak memotong saldo atau mengganggu modal operasional bisnis.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = itemName,
                    onValueChange = { itemName = it },
                    label = { Text("Nama barang (opsional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("wishlist_name_input")
                )
                OutlinedTextField(
                    value = targetPriceInput,
                    onValueChange = { targetPriceInput = it.filter(Char::isDigit) },
                    label = { Text("Harga barang / target (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("wishlist_price_input")
                )
                OutlinedTextField(
                    value = currentSavedInput,
                    onValueChange = { currentSavedInput = it.filter(Char::isDigit) },
                    label = { Text("Tabungan saat ini (opsional, Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SavingCadence.entries.forEach { option ->
                        FilterChip(
                            selected = cadence == option,
                            onClick = { cadence = option },
                            label = { Text(option.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = savingPerCycleInput,
                    onValueChange = { savingPerCycleInput = it.filter(Char::isDigit) },
                    label = { Text("Rencana nabung ${cadence.label.lowercase()} (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("wishlist_saving_input")
                )

                LedgerCard(
                    containerColor = semantic.incomeContainer,
                    contentPadding = PaddingValues(12.dp)
                ) {
                    Text(
                        text = "Estimasi Tercapai",
                        style = MaterialTheme.typography.labelMedium,
                        color = semantic.income
                    )
                    Spacer(Modifier.height(4.dp))
                    when {
                        targetPrice <= 0L -> {
                            Text("Masukkan harga barang untuk mulai menghitung.", style = MaterialTheme.typography.bodySmall)
                        }
                        remainingNeeded == 0L -> {
                            Text(
                                text = "Tabunganmu sudah cukup untuk membeli ${itemName.ifBlank { "barang ini" }}!",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = semantic.income
                            )
                        }
                        savingPerCycle <= 0L -> {
                            Text("Kekurangan: ${formatRupiah(remainingNeeded)}. Isi nominal nabung untuk melihat tanggal estimasi.", style = MaterialTheme.typography.bodySmall)
                        }
                        else -> {
                            val monthsApprox = daysNeeded / 30.0
                            Text(
                                text = formatDateOnly(estimatedDateMillis),
                                style = MoneyMediumStyle.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "Sisa: ${formatRupiah(remainingNeeded)} • $cyclesNeeded ${if (cadence == SavingCadence.DAILY) "hari" else "minggu"} (± ${String.format("%.1f", monthsApprox)} bulan)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        },
        dismissButton = {
            if (targetPrice > 0L && savingPerCycle > 0L && remainingNeeded > 0L) {
                TextButton(
                    onClick = {
                        val summary = buildString {
                            append("Target Wishlist: ${itemName.ifBlank { "Barang Impian" }}\n")
                            append("Harga: ${formatRupiah(targetPrice)}\n")
                            append("Kekurangan: ${formatRupiah(remainingNeeded)}\n")
                            append("Nabung: ${formatRupiah(savingPerCycle)} ${cadence.label.lowercase()}\n")
                            append("Estimasi tercapai: ${formatDateOnly(estimatedDateMillis)} ($daysNeeded hari)")
                        }
                        clipboard.setText(AnnotatedString(summary))
                        onCopied()
                    }
                ) { Text("Salin Hasil") }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Tutup") }
        }
    )
}
