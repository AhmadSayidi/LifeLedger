package com.example.ui.finance

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.util.formatRupiah
import com.example.data.local.entity.InvestmentEntity
import com.example.ui.components.LedgerCard
import com.example.ui.theme.LocalSemanticColors
import com.example.ui.theme.MoneyMediumStyle
import com.example.ui.theme.MoneySmallStyle
import java.util.Locale
import kotlin.math.roundToLong

private enum class AvgBuyInputMode(val label: String) {
    NOMINAL("Input Nominal (Rp)"),
    UNIT("Input Jumlah Unit")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InvestmentAvgBepDialog(
    initialAsset: InvestmentEntity? = null,
    onDismiss: () -> Unit
) {
    val semantic = LocalSemanticColors.current

    var currentUnitsInput by remember(initialAsset) {
        mutableStateOf(
            if (initialAsset != null && initialAsset.units > 0.0) {
                formatUnitInput(initialAsset.units)
            } else ""
        )
    }
    var currentAvgInput by remember(initialAsset) {
        mutableStateOf(
            if (initialAsset != null && initialAsset.averageBuyPrice > 0L) {
                initialAsset.averageBuyPrice.toString()
            } else ""
        )
    }
    var currentMarketInput by remember(initialAsset) {
        mutableStateOf(
            if (initialAsset != null && initialAsset.currentPrice > 0L) {
                initialAsset.currentPrice.toString()
            } else ""
        )
    }

    var inputMode by remember { mutableStateOf(AvgBuyInputMode.NOMINAL) }
    var newBuyPriceInput by remember(initialAsset) {
        mutableStateOf(
            if (initialAsset != null && initialAsset.currentPrice > 0L) {
                initialAsset.currentPrice.toString()
            } else ""
        )
    }
    var newBuyNominalInput by remember { mutableStateOf("") }
    var newBuyUnitsInput by remember { mutableStateOf("") }

    val currentUnits = currentUnitsInput.replace(',', '.').toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val currentAvg = currentAvgInput.filter(Char::isDigit).toLongOrNull() ?: 0L
    val currentMarket = currentMarketInput.filter(Char::isDigit).toLongOrNull() ?: 0L

    val newBuyPrice = newBuyPriceInput.filter(Char::isDigit).toLongOrNull() ?: 0L
    val newBuyUnits = when (inputMode) {
        AvgBuyInputMode.UNIT -> newBuyUnitsInput.replace(',', '.').toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
        AvgBuyInputMode.NOMINAL -> {
            val nominal = newBuyNominalInput.filter(Char::isDigit).toLongOrNull() ?: 0L
            if (newBuyPrice > 0L && nominal > 0L) nominal.toDouble() / newBuyPrice.toDouble() else 0.0
        }
    }
    val newBuyModal = when (inputMode) {
        AvgBuyInputMode.NOMINAL -> newBuyNominalInput.filter(Char::isDigit).toLongOrNull() ?: 0L
        AvgBuyInputMode.UNIT -> (newBuyUnits * newBuyPrice).roundToLong()
    }

    val existingModal = (currentUnits * currentAvg).roundToLong()
    val totalUnitsNew = currentUnits + newBuyUnits
    val totalModalNew = existingModal + newBuyModal
    val newAvgPrice = if (totalUnitsNew > 0.0) {
        (totalModalNew.toDouble() / totalUnitsNew).roundToLong()
    } else 0L

    // Reference price for BEP calculation: prefer explicit market price, fallback to planned buy price
    val referencePrice = when {
        currentMarket > 0L -> currentMarket
        newBuyPrice > 0L -> newBuyPrice
        else -> 0L
    }
    val bepPctNeeded = if (newAvgPrice > 0L && referencePrice > 0L) {
        ((newAvgPrice - referencePrice).toDouble() / referencePrice.toDouble()) * 100.0
    } else null

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("Simulasi Avg & BEP")
                if (initialAsset != null) {
                    Text(
                        text = initialAsset.assetName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Posisi Saat Ini", style = MaterialTheme.typography.labelLarge, color = semantic.transfer)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = currentUnitsInput,
                        onValueChange = { currentUnitsInput = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' } },
                        label = { Text("Unit") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("avg_calc_current_units")
                    )
                    OutlinedTextField(
                        value = currentAvgInput,
                        onValueChange = { currentAvgInput = it.filter(Char::isDigit) },
                        label = { Text("Avg Beli (Rp)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1.3f).testTag("avg_calc_current_avg")
                    )
                }
                OutlinedTextField(
                    value = currentMarketInput,
                    onValueChange = { currentMarketInput = it.filter(Char::isDigit) },
                    label = { Text("Harga Pasar Saat Ini (opsional, Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                HorizontalDivider()

                Text("Rencana Beli Baru", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AvgBuyInputMode.entries.forEach { mode ->
                        FilterChip(
                            selected = inputMode == mode,
                            onClick = { inputMode = mode },
                            label = { Text(mode.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = newBuyPriceInput,
                    onValueChange = { newBuyPriceInput = it.filter(Char::isDigit) },
                    label = { Text("Harga Beli Baru / unit (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("avg_calc_new_price")
                )
                if (inputMode == AvgBuyInputMode.NOMINAL) {
                    OutlinedTextField(
                        value = newBuyNominalInput,
                        onValueChange = { newBuyNominalInput = it.filter(Char::isDigit) },
                        label = { Text("Nominal Beli Baru (Rp)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("avg_calc_new_nominal")
                    )
                } else {
                    OutlinedTextField(
                        value = newBuyUnitsInput,
                        onValueChange = { newBuyUnitsInput = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' } },
                        label = { Text("Jumlah Unit Baru") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("avg_calc_new_units")
                    )
                }

                Spacer(Modifier.height(2.dp))

                LedgerCard(
                    containerColor = semantic.transferContainer,
                    contentPadding = PaddingValues(12.dp)
                ) {
                    Text(
                        text = "Hasil Simulasi",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = semantic.transfer
                    )
                    Spacer(Modifier.height(6.dp))
                    SimRow("Total Unit Baru", "${formatUnitInput(totalUnitsNew)} unit")
                    SimRow("Total Modal Baru", formatRupiah(totalModalNew))
                    Spacer(Modifier.height(4.dp))
                    HorizontalDivider()
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Harga Rata-Rata Baru", style = MaterialTheme.typography.bodySmall)
                        Text(
                            text = formatRupiah(newAvgPrice),
                            style = MoneyMediumStyle.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    val bepText = when {
                        bepPctNeeded == null || newAvgPrice == 0L -> "Isi harga beli/pasar untuk hitung BEP"
                        bepPctNeeded <= 0.0 -> "Sudah BEP / Profit (${String.format(Locale.US, "%.2f", kotlin.math.abs(bepPctNeeded))}% di atas avg)"
                        else -> "Butuh naik +${String.format(Locale.US, "%.2f", bepPctNeeded)}% dari ${formatRupiah(referencePrice)} untuk BEP"
                    }
                    Text(
                        text = bepText,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = when {
                            bepPctNeeded == null -> MaterialTheme.colorScheme.onSurfaceVariant
                            bepPctNeeded <= 0.0 -> semantic.income
                            else -> semantic.expense
                        }
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Tutup") }
        }
    )
}

@Composable
private fun SimRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MoneySmallStyle.copy(fontWeight = FontWeight.SemiBold))
    }
}

private fun formatUnitInput(units: Double): String {
    return if (units % 1.0 == 0.0) {
        units.roundToLong().toString()
    } else {
        String.format(Locale.US, "%.4f", units).trimEnd('0').trimEnd('.')
    }
}
