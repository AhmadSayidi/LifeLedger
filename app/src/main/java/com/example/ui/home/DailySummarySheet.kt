package com.example.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.NorthEast
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.SouthWest
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.util.DailySummaryBuilder
import com.example.core.util.DailySummaryData
import com.example.core.util.formatRupiah
import com.example.core.util.formatSignedRupiah
import com.example.core.util.todayIsoDate
import com.example.ui.components.IconCircleBadge
import com.example.ui.components.LedgerCard
import com.example.ui.state.MainUiState
import com.example.ui.theme.LocalSemanticColors
import com.example.ui.theme.MoneyMediumStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DailySummarySheet(
    state: MainUiState,
    onInsertToJournal: (DailySummaryData) -> Unit,
    onCopied: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val clipboard = LocalClipboardManager.current
    val semantic = LocalSemanticColors.current
    val privacy = state.prefs.isPrivacyEnabled
    val today = remember { todayIsoDate() }

    val summary = remember(
        today,
        state.finance.transactions,
        state.finance.pulsaTransactions,
        state.life.habits,
        state.life.habitLogs,
        state.life.latestMoodToday
    ) {
        DailySummaryBuilder.build(
            isoDate = today,
            transactions = state.finance.transactions,
            pulsaTransactions = state.finance.pulsaTransactions,
            habits = state.life.habits,
            habitLogs = state.life.habitLogs,
            latestMoodToday = state.life.latestMoodToday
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
                .padding(start = 20.dp, end = 20.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column {
                Text("Rekap Hari Ini", style = MaterialTheme.typography.headlineSmall)
                Text(
                    text = "Tutup buku • ${summary.displayDate}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Cashflow today
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LedgerCard(
                    containerColor = semantic.incomeContainer,
                    contentPadding = PaddingValues(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.SouthWest, contentDescription = null, tint = semantic.income, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Uang Masuk", style = MaterialTheme.typography.labelSmall, color = semantic.income)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = formatRupiah(summary.incomeToday, privacy),
                        style = MoneyMediumStyle,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                LedgerCard(
                    containerColor = semantic.expenseContainer,
                    contentPadding = PaddingValues(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.NorthEast, contentDescription = null, tint = semantic.expense, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Uang Keluar", style = MaterialTheme.typography.labelSmall, color = semantic.expense)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = formatRupiah(summary.expenseToday, privacy),
                        style = MoneyMediumStyle,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }

            // Pulsa profit + Net summary
            LedgerCard(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                contentPadding = PaddingValues(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Selisih Kas Hari Ini", style = MaterialTheme.typography.labelLarge)
                    Text(
                        text = if (privacy) "••••" else formatSignedRupiah(summary.netToday),
                        style = MoneyMediumStyle.copy(fontWeight = FontWeight.Bold),
                        color = if (summary.netToday >= 0L) semantic.income else semantic.expense
                    )
                }
                Spacer(Modifier.height(8.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconCircleBadge(
                        icon = Icons.Outlined.PhoneAndroid,
                        tint = semantic.business,
                        containerColor = semantic.businessContainer,
                        size = 36.dp,
                        iconSize = 18.dp
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Laba Bersih Bisnis Pulsa", style = MaterialTheme.typography.labelLarge)
                        Text(
                            "${summary.pulsaCountToday} transaksi sukses hari ini",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = if (privacy) "••••" else formatSignedRupiah(summary.pulsaProfitToday),
                        style = MoneyMediumStyle,
                        color = if (summary.pulsaProfitToday >= 0L) semantic.income else semantic.expense
                    )
                }
            }

            // Habit & Mood row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LedgerCard(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    contentPadding = PaddingValues(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.LocalFireDepartment, contentDescription = null, tint = semantic.business, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Kebiasaan", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text("${summary.habitsDone} / ${summary.habitsTotal} selesai", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { if (summary.habitsTotal == 0) 0f else summary.habitsDone.toFloat() / summary.habitsTotal.toFloat() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                    )
                }
                LedgerCard(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    contentPadding = PaddingValues(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Mood Hari Ini", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(summary.moodEmoji, style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.width(6.dp))
                        Text(summary.moodLabel, style = MaterialTheme.typography.titleSmall)
                    }
                }
            }

            // Action buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FilledTonalButton(
                    onClick = {
                        val plain = DailySummaryBuilder.formatAsPlainText(summary)
                        clipboard.setText(AnnotatedString(plain))
                        onCopied()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("daily_summary_copy_btn")
                ) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Salin Teks")
                }
                Button(
                    onClick = {
                        onInsertToJournal(summary)
                        onDismiss()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("daily_summary_journal_btn")
                ) {
                    Icon(Icons.Outlined.Book, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Ke Jurnal")
                }
            }
        }
    }
}
