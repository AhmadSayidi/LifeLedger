package com.example.ui.finance

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.util.formatRupiah
import com.example.core.util.todayIsoDate
import com.example.data.export.MonthlyReportCalculator
import com.example.data.export.MonthlyReportData
import com.example.ui.components.LedgerCard
import com.example.ui.components.PrivacyAmountText
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.state.MainUiState
import com.example.ui.theme.LocalSemanticColors
import com.example.ui.theme.MoneyHeroStyle
import com.example.ui.theme.MoneyMediumStyle
import com.example.ui.theme.MoneySmallStyle
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

private fun shiftMonthKey(monthKey: String, deltaMonths: Int): String {
    val sdf = SimpleDateFormat("yyyy-MM", Locale.US)
    val cal = Calendar.getInstance()
    cal.time = sdf.parse(monthKey) ?: cal.time
    cal.add(Calendar.MONTH, deltaMonths)
    return sdf.format(cal.time)
}

@Composable
fun MonthlyReportScreen(
    state: MainUiState,
    snackbarHostState: SnackbarHostState,
    onExportCsv: (MonthlyReportData) -> Unit,
    onExportPdf: (MonthlyReportData) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val semantic = LocalSemanticColors.current
    val privacy = state.prefs.isPrivacyEnabled
    val cycleStartDay = state.prefs.paydayCycleStartDay
    val currentMonthKey = remember(cycleStartDay) {
        com.example.core.util.BillingCycleHelper.currentCycle(todayIsoDate(), cycleStartDay).monthKey
    }
    var monthKey by remember(currentMonthKey) { mutableStateOf(currentMonthKey) }

    val report = remember(
        monthKey,
        cycleStartDay,
        state.finance.transactions,
        state.finance.categories,
        state.finance.pulsaTransactions
    ) {
        MonthlyReportCalculator.calculate(
            monthKey = monthKey,
            transactions = state.finance.transactions,
            categories = state.finance.categories,
            pulsaTransactions = state.finance.pulsaTransactions,
            cycleStartDay = cycleStartDay
        )
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 36.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("report_back_button")
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Kembali")
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Laporan Bulanan", style = MaterialTheme.typography.headlineSmall)
                            Text(
                                "Grafik arus kas, kategori terbesar & laba bersih pulsa",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Month switcher
                item {
                    LedgerCard(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            IconButton(
                                onClick = { monthKey = shiftMonthKey(monthKey, -1) },
                                modifier = Modifier.testTag("report_prev_month")
                            ) {
                                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, contentDescription = "Bulan sebelumnya")
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = report.monthLabel,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = "${report.transactionCount} transaksi tercatat",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f)
                                )
                            }
                            IconButton(
                                onClick = { monthKey = shiftMonthKey(monthKey, 1) },
                                modifier = Modifier.testTag("report_next_month")
                            ) {
                                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = "Bulan berikutnya")
                            }
                        }
                    }
                }

                // Cashflow Chart Card
                item {
                    LedgerCard(contentPadding = PaddingValues(16.dp)) {
                        Text("Pemasukan vs Pengeluaran", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text("Pemasukan", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                PrivacyAmountText(
                                    amount = report.totalIncome,
                                    isPrivacyEnabled = privacy,
                                    style = MoneyMediumStyle,
                                    color = semantic.income
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("Pengeluaran", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                PrivacyAmountText(
                                    amount = report.totalExpense,
                                    isPrivacyEnabled = privacy,
                                    style = MoneyMediumStyle,
                                    color = semantic.expense
                                )
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        IncomeExpenseBarChart(
                            income = report.totalIncome,
                            expense = report.totalExpense,
                            incomeColor = semantic.income,
                            expenseColor = semantic.expense,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                        )
                        Spacer(Modifier.height(12.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Arus Kas Bersih", style = MaterialTheme.typography.labelLarge)
                            PrivacyAmountText(
                                amount = report.netCashflow,
                                isPrivacyEnabled = privacy,
                                style = MoneyMediumStyle.copy(fontWeight = FontWeight.Bold),
                                color = if (report.netCashflow >= 0L) semantic.income else semantic.expense,
                                signed = true
                            )
                        }
                    }
                }

                // Pulsa Net Profit Card
                item { SectionHeader(title = "Ringkasan Laba Bersih Bisnis Pulsa") }
                item {
                    LedgerCard(containerColor = semantic.businessContainer, contentPadding = PaddingValues(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Laba Bersih Bulan Ini", style = MaterialTheme.typography.labelLarge, color = semantic.business)
                            StatusPill(
                                text = "${report.pulsaCountSuccess} Sukses",
                                textColor = semantic.income,
                                containerColor = semantic.incomeContainer
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        PrivacyAmountText(
                            amount = report.pulsaNetProfit,
                            isPrivacyEnabled = privacy,
                            style = MoneyHeroStyle,
                            color = if (report.pulsaNetProfit >= 0L) semantic.income else semantic.expense,
                            signed = report.pulsaNetProfit < 0L
                        )
                        Spacer(Modifier.height(12.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        Spacer(Modifier.height(10.dp))
                        ReportMetricRow("Total Omzet Pulsa", report.pulsaOmzet, privacy, MaterialTheme.colorScheme.onTertiaryContainer)
                        ReportMetricRow("Total Modal", report.pulsaModal, privacy, MaterialTheme.colorScheme.onTertiaryContainer)
                        ReportMetricRow("Total Biaya Admin (ADM) Transfer", report.totalTransferAdminFee, privacy, semantic.expense)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Rumus: Omzet − Modal − Total ADM Transfer bulan berjalan.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.72f)
                        )
                    }
                }

                // Top Expense Categories
                item { SectionHeader(title = "Kategori Pengeluaran Terbesar") }
                item {
                    LedgerCard(contentPadding = PaddingValues(16.dp)) {
                        if (report.topExpenseCategories.isEmpty()) {
                            Text(
                                text = "Belum ada pengeluaran tercatat pada ${report.monthLabel}.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                report.topExpenseCategories.forEachIndexed { idx, slice ->
                                    val barColor = when (idx) {
                                        0 -> semantic.expense
                                        1 -> semantic.business
                                        2 -> semantic.transfer
                                        else -> MaterialTheme.colorScheme.primary
                                    }
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = slice.categoryName,
                                                style = MaterialTheme.typography.titleSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = if (privacy) "••••" else "${formatRupiah(slice.totalAmount)} (${String.format(Locale.US, "%.0f%%", slice.shareFraction * 100f)})",
                                                style = MoneySmallStyle,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        LinearProgressIndicator(
                                            progress = { slice.shareFraction.coerceIn(0f, 1f) },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(8.dp)
                                                .clip(CircleShape),
                                            color = barColor,
                                            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Export Actions
                item { SectionHeader(title = "Export ke Download/LifeLedger") }
                item {
                    LedgerCard(contentPadding = PaddingValues(16.dp)) {
                        Text(
                            text = "File disimpan lokal tanpa izin penyimpanan tambahan di folder Download/LifeLedger.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            FilledTonalButton(
                                onClick = { onExportCsv(report) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("report_export_csv_btn")
                            ) {
                                Icon(Icons.Outlined.Description, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Export CSV")
                            }
                            Button(
                                onClick = { onExportPdf(report) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("report_export_pdf_btn")
                            ) {
                                Icon(Icons.Outlined.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Export PDF")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportMetricRow(
    label: String,
    amount: Long,
    privacy: Boolean,
    valueColor: Color
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f)
        )
        PrivacyAmountText(
            amount = amount,
            isPrivacyEnabled = privacy,
            style = MoneySmallStyle.copy(fontWeight = FontWeight.SemiBold),
            color = valueColor
        )
    }
}

@Composable
private fun IncomeExpenseBarChart(
    income: Long,
    expense: Long,
    incomeColor: Color,
    expenseColor: Color,
    trackColor: Color
) {
    val maxVal = maxOf(income, expense, 1L).toFloat()
    val incomeFraction = (income.toFloat() / maxVal).coerceIn(0f, 1f)
    val expenseFraction = (expense.toFloat() / maxVal).coerceIn(0f, 1f)

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Masuk",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(52.dp)
            )
            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .height(18.dp)
                    .clip(RoundedCornerShape(9.dp))
            ) {
                drawRoundRect(
                    color = trackColor,
                    topLeft = Offset.Zero,
                    size = size,
                    cornerRadius = CornerRadius(size.height / 2f, size.height / 2f)
                )
                if (incomeFraction > 0f) {
                    drawRoundRect(
                        color = incomeColor,
                        topLeft = Offset.Zero,
                        size = Size(size.width * incomeFraction, size.height),
                        cornerRadius = CornerRadius(size.height / 2f, size.height / 2f)
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Keluar",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(52.dp)
            )
            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .height(18.dp)
                    .clip(RoundedCornerShape(9.dp))
            ) {
                drawRoundRect(
                    color = trackColor,
                    topLeft = Offset.Zero,
                    size = size,
                    cornerRadius = CornerRadius(size.height / 2f, size.height / 2f)
                )
                if (expenseFraction > 0f) {
                    drawRoundRect(
                        color = expenseColor,
                        topLeft = Offset.Zero,
                        size = Size(size.width * expenseFraction, size.height),
                        cornerRadius = CornerRadius(size.height / 2f, size.height / 2f)
                    )
                }
            }
        }
    }
}
