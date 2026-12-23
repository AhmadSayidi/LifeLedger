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
import androidx.compose.foundation.layout.width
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
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.model.DebtDirection
import com.example.core.model.DebtStatus
import com.example.core.util.formatRupiah
import com.example.data.local.entity.DebtEntity
import com.example.ui.components.LedgerCard
import com.example.ui.theme.LocalSemanticColors
import com.example.ui.theme.MoneySmallStyle
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

private enum class PayoffMethod(val label: String, val desc: String) {
    SNOWBALL("Snowball", "Nominal sisa terkecil dulu untuk motivasi cepat"),
    AVALANCHE("Avalanche", "Bunga / prioritas terbesar dulu untuk hemat biaya")
}

private data class PayoffStep(
    val order: Int,
    val name: String,
    val remaining: Long,
    val ratePct: Double,
    val monthsUntilPaid: Int,
    val estimatedDateLabel: String
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DebtPayoffPlannerDialog(
    debts: List<DebtEntity>,
    onDismiss: () -> Unit
) {
    val semantic = LocalSemanticColors.current
    val unpaidHutang = remember(debts) {
        debts.filter {
            it.direction == DebtDirection.HUTANG &&
                it.status != DebtStatus.LUNAS &&
                (it.principalAmount - it.paidAmount) > 0L
        }
    }

    var method by remember { mutableStateOf(PayoffMethod.SNOWBALL) }
    var monthlyBudgetInput by remember { mutableStateOf("500000") }
    val priorityRates = remember(unpaidHutang) {
        mutableStateMapOf<Long, String>().apply {
            unpaidHutang.forEach { put(it.id, "0") }
        }
    }

    val monthlyBudget = monthlyBudgetInput.filter(Char::isDigit).toLongOrNull() ?: 0L
    val monthFmt = remember { SimpleDateFormat("MMM yyyy", Locale("in", "ID")) }

    val plan = remember(unpaidHutang, method, monthlyBudget, priorityRates.toMap()) {
        if (unpaidHutang.isEmpty() || monthlyBudget <= 0L) {
            emptyList()
        } else {
            val ordered = when (method) {
                PayoffMethod.SNOWBALL -> unpaidHutang.sortedBy { (it.principalAmount - it.paidAmount).coerceAtLeast(0L) }
                PayoffMethod.AVALANCHE -> unpaidHutang.sortedByDescending {
                    priorityRates[it.id]?.replace(',', '.')?.toDoubleOrNull() ?: 0.0
                }
            }
            var cumulativeRemaining = 0L
            ordered.mapIndexed { idx, d ->
                val rem = (d.principalAmount - d.paidAmount).coerceAtLeast(0L)
                cumulativeRemaining += rem
                val months = kotlin.math.ceil(cumulativeRemaining.toDouble() / monthlyBudget.toDouble()).toInt().coerceAtLeast(1)
                val cal = Calendar.getInstance().apply { add(Calendar.MONTH, months) }
                PayoffStep(
                    order = idx + 1,
                    name = d.personName,
                    remaining = rem,
                    ratePct = priorityRates[d.id]?.replace(',', '.')?.toDoubleOrNull() ?: 0.0,
                    monthsUntilPaid = months,
                    estimatedDateLabel = monthFmt.format(cal.time)
                )
            }
        }
    }

    val totalDebt = unpaidHutang.sumOf { (it.principalAmount - it.paidAmount).coerceAtLeast(0L) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rencana Bebas Hutang") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (unpaidHutang.isEmpty()) {
                    Text(
                        text = "Hebat! Saat ini tidak ada hutang yang belum lunas.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = semantic.income
                    )
                } else {
                    Text(
                        text = "Total sisa hutang: ${formatRupiah(totalDebt)} (${unpaidHutang.size} pos)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PayoffMethod.entries.forEach { m ->
                            FilterChip(
                                selected = method == m,
                                onClick = { method = m },
                                label = { Text(m.label) },
                                modifier = Modifier.testTag("payoff_method_${m.name.lowercase()}")
                            )
                        }
                    }
                    Text(method.desc, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                    OutlinedTextField(
                        value = monthlyBudgetInput,
                        onValueChange = { monthlyBudgetInput = it.filter(Char::isDigit) },
                        label = { Text("Anggaran bayar hutang / bulan (Rp)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("payoff_budget_input")
                    )

                    if (method == PayoffMethod.AVALANCHE) {
                        Text("Skor Bunga / Prioritas per Hutang (%)", style = MaterialTheme.typography.labelMedium)
                        unpaidHutang.forEach { d ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(d.personName, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                Spacer(Modifier.width(8.dp))
                                OutlinedTextField(
                                    value = priorityRates[d.id] ?: "0",
                                    onValueChange = { priorityRates[d.id] = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' } },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier.width(86.dp)
                                )
                            }
                        }
                    }

                    if (plan.isNotEmpty()) {
                        LedgerCard(
                            containerColor = semantic.incomeContainer,
                            contentPadding = PaddingValues(12.dp)
                        ) {
                            val totalMonths = plan.last().monthsUntilPaid
                            Text(
                                text = "Estimasi Bebas Hutang: ${plan.last().estimatedDateLabel} ($totalMonths bulan)",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = semantic.income
                            )
                            Spacer(Modifier.height(6.dp))
                            plan.forEachIndexed { idx, step ->
                                if (idx > 0) HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${step.order}. ${step.name}", style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold))
                                        Text(
                                            text = "Sisa ${formatRupiah(step.remaining)}" +
                                                if (method == PayoffMethod.AVALANCHE && step.ratePct > 0.0) " • ${step.ratePct}%" else "",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(step.estimatedDateLabel, style = MoneySmallStyle.copy(fontWeight = FontWeight.Bold), color = semantic.income)
                                        Text("Bln ke-${step.monthsUntilPaid}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Tutup") }
        }
    )
}
