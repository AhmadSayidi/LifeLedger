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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import com.example.core.model.AccountType
import com.example.core.util.formatRupiah
import com.example.data.local.entity.AccountEntity
import com.example.ui.components.LedgerCard
import com.example.ui.theme.LocalSemanticColors
import com.example.ui.theme.MoneySmallStyle
import kotlin.math.roundToLong

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PulsaRebalanceDialog(
    defaultNetProfit: Long,
    accounts: List<AccountEntity>,
    onConfirm: (
        sourceBusinessAccountId: Long,
        investAccountId: Long?,
        personalAccountId: Long?,
        totalProfit: Long,
        reinvestPct: Int,
        saveInvestPct: Int,
        privePct: Int
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val semantic = LocalSemanticColors.current
    val businessAccounts = accounts.filter { it.type == AccountType.BISNIS }.ifEmpty { accounts }
    val investAccounts = accounts.filter { it.type == AccountType.INVESTASI }.ifEmpty { accounts }
    val personalAccounts = accounts.filter { it.type == AccountType.PRIBADI }.ifEmpty { accounts }

    var profitInput by remember(defaultNetProfit) { mutableStateOf(defaultNetProfit.coerceAtLeast(0L).toString()) }
    var reinvestPctInput by remember { mutableStateOf("50") }
    var saveInvestPctInput by remember { mutableStateOf("30") }
    var privePctInput by remember { mutableStateOf("20") }

    var sourceAccId by remember(businessAccounts) { mutableStateOf(businessAccounts.firstOrNull()?.id) }
    var investAccId by remember(investAccounts) { mutableStateOf(investAccounts.firstOrNull()?.id) }
    var personalAccId by remember(personalAccounts) { mutableStateOf(personalAccounts.firstOrNull()?.id) }

    val profit = profitInput.filter(Char::isDigit).toLongOrNull() ?: 0L
    val rPct = reinvestPctInput.filter(Char::isDigit).toIntOrNull()?.coerceIn(0, 100) ?: 0
    val iPct = saveInvestPctInput.filter(Char::isDigit).toIntOrNull()?.coerceIn(0, 100) ?: 0
    val pPct = privePctInput.filter(Char::isDigit).toIntOrNull()?.coerceIn(0, 100) ?: 0
    val totalPct = rPct + iPct + pPct

    val reinvestAmt = ((profit * rPct) / 100.0).roundToLong()
    val investAmt = ((profit * iPct) / 100.0).roundToLong()
    val priveAmt = (profit - reinvestAmt - investAmt).coerceAtLeast(0L)

    val canConfirm = profit > 0L && totalPct == 100 && sourceAccId != null

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Bagi Untung (Rebalance)") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Bagi laba bersih Bisnis Pulsa secara otomatis ke pos modal putar, tabungan/investasi, dan prive pribadi.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = profitInput,
                    onValueChange = { profitInput = it.filter(Char::isDigit) },
                    label = { Text("Laba Bersih yang Dibagi (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("rebalance_profit_input")
                )

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = reinvestPctInput,
                        onValueChange = { reinvestPctInput = it.filter(Char::isDigit).take(3) },
                        label = { Text("Modal %") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = saveInvestPctInput,
                        onValueChange = { saveInvestPctInput = it.filter(Char::isDigit).take(3) },
                        label = { Text("Invest %") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = privePctInput,
                        onValueChange = { privePctInput = it.filter(Char::isDigit).take(3) },
                        label = { Text("Prive %") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (totalPct != 100) {
                    Text(
                        text = "Total persentase harus 100% (saat ini $totalPct%).",
                        style = MaterialTheme.typography.labelSmall,
                        color = semantic.expense
                    )
                }

                Text("Rekening Sumber (Bisnis Pulsa)", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    businessAccounts.forEach { acc ->
                        FilterChip(
                            selected = sourceAccId == acc.id,
                            onClick = { sourceAccId = acc.id },
                            label = { Text(acc.name) }
                        )
                    }
                }

                Text("Tujuan Tabungan / Investasi", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    investAccounts.forEach { acc ->
                        FilterChip(
                            selected = investAccId == acc.id,
                            onClick = { investAccId = acc.id },
                            label = { Text(acc.name) }
                        )
                    }
                }

                Text("Tujuan Uang Pribadi (Prive)", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    personalAccounts.forEach { acc ->
                        FilterChip(
                            selected = personalAccId == acc.id,
                            onClick = { personalAccId = acc.id },
                            label = { Text(acc.name) }
                        )
                    }
                }

                LedgerCard(
                    containerColor = semantic.businessContainer,
                    contentPadding = PaddingValues(12.dp)
                ) {
                    Text("Preview Pembagian", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = semantic.business)
                    Spacer(Modifier.height(4.dp))
                    PreviewLine("Tetap Putar Modal ($rPct%)", formatRupiah(reinvestAmt))
                    PreviewLine("Transfer Investasi ($iPct%)", formatRupiah(investAmt))
                    PreviewLine("Tarik Untung / Prive ($pPct%)", formatRupiah(priveAmt))
                    Spacer(Modifier.height(4.dp))
                    HorizontalDivider()
                    Text(
                        text = "Hanya pos Investasi & Prive yang dibuat transaksi Transfer otomatis. Porsi Modal tetap mengendap di rekening Bisnis.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val src = sourceAccId ?: return@Button
                    onConfirm(src, investAccId, personalAccId, profit, rPct, iPct, pPct)
                },
                enabled = canConfirm,
                modifier = Modifier.testTag("rebalance_confirm_btn")
            ) { Text("Bagi Untung") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@Composable
private fun PreviewLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall)
        Text(value, style = MoneySmallStyle.copy(fontWeight = FontWeight.SemiBold))
    }
}
