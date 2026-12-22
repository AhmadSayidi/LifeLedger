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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.util.formatRupiah
import com.example.core.util.formatSignedRupiah
import com.example.data.import_pulsa.PulsaImportReport
import com.example.data.local.entity.PulsaTransactionEntity
import com.example.ui.components.LedgerCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalSemanticColors
import com.example.ui.theme.MoneyMediumStyle
import com.example.ui.theme.MoneySmallStyle
import kotlin.math.ceil

private fun roundUpToThousand(amount: Long): Long {
    if (amount <= 0L) return 0L
    return (ceil(amount / 1000.0) * 1000.0).toLong()
}

@Composable
fun PulsaImportReportDialog(
    report: PulsaImportReport,
    onDismiss: () -> Unit,
    onOpenReview: () -> Unit
) {
    val semantic = LocalSemanticColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Hasil Impor Excel Pulsa") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "${report.fileName} (${report.sheetName})",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                LedgerCard(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    contentPadding = PaddingValues(12.dp)
                ) {
                    ReportRow("Total baris terbaca", "${report.totalDataRows}")
                    ReportRow(
                        "Berhasil diimpor (SUKSES)",
                        "${report.importedCount}",
                        valueColor = semantic.income
                    )
                    ReportRow(
                        "Dilewati (bukan SUKSES)",
                        "${report.skippedNonSuccess}",
                        valueColor = semantic.business
                    )
                    ReportRow(
                        "Dilewati (ID duplikat)",
                        "${report.skippedDuplicates}",
                        valueColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (report.skippedInvalid > 0) {
                        ReportRow(
                            "Baris kosong / tidak valid",
                            "${report.skippedInvalid}",
                            valueColor = semantic.expense
                        )
                    }
                }
                Text(
                    text = if (report.importedCount > 0) {
                        "Kolom 'Harga' dari Excel disimpan sebagai Modal. Lanjutkan ke Review Harga Jual untuk mengatur harga jual dan menghitung laba bersih."
                    } else {
                        "Tidak ada transaksi SUKSES baru yang perlu diimpor."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            if (report.importedCount > 0) {
                Button(
                    onClick = {
                        onDismiss()
                        onOpenReview()
                    },
                    modifier = Modifier.testTag("pulsa_open_review_from_report")
                ) {
                    Text("Review Harga Jual")
                }
            } else {
                Button(onClick = onDismiss) { Text("Tutup") }
            }
        },
        dismissButton = {
            if (report.importedCount > 0) {
                TextButton(onClick = onDismiss) { Text("Nanti") }
            }
        }
    )
}

@Composable
private fun ReportRow(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.labelLarge, color = valueColor)
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PulsaPriceReviewSheet(
    pendingItems: List<PulsaTransactionEntity>,
    onSavePrices: (List<PulsaTransactionEntity>) -> Unit,
    onDismiss: () -> Unit
) {
    val semantic = LocalSemanticColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val priceDrafts = remember(pendingItems.map { it.id }) {
        mutableStateMapOf<Long, String>().apply {
            pendingItems.forEach { item ->
                val baseCost = item.costPrice ?: item.price
                val initialSell = if (item.price > baseCost) item.price else baseCost
                put(item.id, initialSell.toString())
            }
        }
    }

    val totalModal = pendingItems.sumOf { it.costPrice ?: it.price }
    val totalSell = pendingItems.sumOf { priceDrafts[it.id]?.toLongOrNull() ?: (it.costPrice ?: it.price) }
    val totalProfit = totalSell - totalModal

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Review Harga Jual (${pendingItems.size})", style = MaterialTheme.typography.titleLarge)
            Text(
                "Harga dari Excel tersimpan sebagai Modal. Pilih markup cepat atau ubah harga jual per item.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Bulk markup buttons
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilledTonalButton(
                    onClick = {
                        pendingItems.forEach { item ->
                            val modal = item.costPrice ?: item.price
                            priceDrafts[item.id] = (modal + 2_000L).toString()
                        }
                    },
                    modifier = Modifier.testTag("pulsa_bulk_markup_2k")
                ) { Text("Semua +Rp 2.000") }

                FilledTonalButton(
                    onClick = {
                        pendingItems.forEach { item ->
                            val modal = item.costPrice ?: item.price
                            priceDrafts[item.id] = (modal + 3_000L).toString()
                        }
                    },
                    modifier = Modifier.testTag("pulsa_bulk_markup_3k")
                ) { Text("Semua +Rp 3.000") }

                OutlinedButton(
                    onClick = {
                        pendingItems.forEach { item ->
                            val current = priceDrafts[item.id]?.toLongOrNull() ?: (item.costPrice ?: item.price)
                            priceDrafts[item.id] = roundUpToThousand(current).toString()
                        }
                    },
                    modifier = Modifier.testTag("pulsa_bulk_round_1k")
                ) { Text("Bulatkan ke 1.000") }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(vertical = 4.dp)
            ) {
                items(pendingItems, key = { "review_${it.id}" }) { item ->
                    val modal = item.costPrice ?: item.price
                    val sellText = priceDrafts[item.id].orEmpty()
                    val sellVal = sellText.toLongOrNull() ?: 0L
                    val profit = sellVal - modal

                    LedgerCard(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        contentPadding = PaddingValues(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${item.product} ${item.nominal}".trim(),
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${item.provider} • ${item.externalId}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "Modal: ${formatRupiah(modal)}",
                                    style = MoneySmallStyle,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusPill(
                                text = "Laba ${formatSignedRupiah(profit)}",
                                textColor = if (profit >= 0L) semantic.income else semantic.expense,
                                containerColor = if (profit >= 0L) semantic.incomeContainer else semantic.expenseContainer
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = sellText,
                                onValueChange = { raw ->
                                    priceDrafts[item.id] = raw.filter(Char::isDigit)
                                },
                                label = { Text("Harga Jual (Rp)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = { priceDrafts[item.id] = (modal + 2_000L).toString() }) {
                                Text("+2rb")
                            }
                            TextButton(onClick = { priceDrafts[item.id] = (modal + 3_000L).toString() }) {
                                Text("+3rb")
                            }
                            TextButton(onClick = {
                                val base = priceDrafts[item.id]?.toLongOrNull() ?: modal
                                priceDrafts[item.id] = roundUpToThousand(base).toString()
                            }) {
                                Text("Bulat")
                            }
                        }
                    }
                }
            }

            HorizontalDivider()
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Total Modal", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(formatRupiah(totalModal), style = MoneySmallStyle)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Total Omzet", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(formatRupiah(totalSell), style = MoneySmallStyle)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Estimasi Laba Bersih", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        formatSignedRupiah(totalProfit),
                        style = MoneyMediumStyle,
                        color = if (totalProfit >= 0L) semantic.income else semantic.expense
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                ) { Text("Nanti") }
                Spacer(Modifier.width(4.dp))
                Button(
                    onClick = {
                        val updates = pendingItems.map { item ->
                            val modal = item.costPrice ?: item.price
                            val chosenSell = (priceDrafts[item.id]?.toLongOrNull() ?: modal).coerceAtLeast(0L)
                            item.copy(
                                price = chosenSell,
                                costPrice = modal,
                                isPricePending = false
                            )
                        }
                        onSavePrices(updates)
                    },
                    modifier = Modifier
                        .weight(1.4f)
                        .testTag("pulsa_save_review_prices")
                ) {
                    Text("Simpan Semua Harga Jual")
                }
            }
        }
    }
}
