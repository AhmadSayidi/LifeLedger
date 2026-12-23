package com.example.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.model.DebtDirection
import com.example.core.util.formatRupiah
import com.example.data.local.entity.NotificationTxDraftEntity
import com.example.ui.components.LedgerCard
import com.example.ui.components.PrivacyAmountText
import com.example.ui.state.MainUiState
import com.example.ui.theme.LocalSemanticColors
import com.example.ui.theme.MoneyMediumStyle
import com.example.ui.theme.MoneySmallStyle
import kotlin.math.roundToInt
import kotlin.math.roundToLong

@Composable
fun NetWorthDashboardCard(
    state: MainUiState,
    privacy: Boolean,
    modifier: Modifier = Modifier
) {
    val semantic = LocalSemanticColors.current
    var expanded by remember { mutableStateOf(false) }

    val pulsaOn = state.prefs.modulePulsaEnabled
    val investOn = state.prefs.moduleInvestmentsEnabled
    val personalBalance = state.finance.balances.personalBalance
    val businessBalance = if (pulsaOn) state.finance.balances.businessBalance else 0L
    val investMarketValue = if (investOn) state.finance.investments.sumOf { (it.units * it.currentPrice).roundToLong() } else 0L
    val totalPiutang = state.finance.debts
        .filter { it.direction == DebtDirection.PIUTANG }
        .sumOf { (it.principalAmount - it.paidAmount).coerceAtLeast(0L) }
    val totalHutang = state.finance.debts
        .filter { it.direction == DebtDirection.HUTANG }
        .sumOf { (it.principalAmount - it.paidAmount).coerceAtLeast(0L) }

    val totalAssets = personalBalance + businessBalance + investMarketValue + totalPiutang
    val netWorth = totalAssets - totalHutang

    LedgerCard(
        modifier = modifier.testTag("home_net_worth_card"),
        onClick = { expanded = !expanded },
        contentPadding = PaddingValues(16.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(
                    imageVector = Icons.Outlined.AccountBalance,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(
                        text = "Kekayaan Bersih (Net Worth)",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    PrivacyAmountText(
                        amount = netWorth,
                        isPrivacyEnabled = privacy,
                        style = MoneyMediumStyle.copy(fontWeight = FontWeight.Bold),
                        color = if (netWorth >= 0L) semantic.income else semantic.expense
                    )
                }
            }
            Icon(
                imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                contentDescription = if (expanded) "Tutup rincian" else "Lihat rincian aset dan kewajiban",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        AnimatedVisibility(visible = expanded) {
            Column(
                modifier = Modifier.padding(top = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                HorizontalDivider()
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Aset (${formatRupiah(totalAssets, privacy)})",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = semantic.income
                )
                NetWorthRow("Saldo Pribadi", personalBalance, privacy)
                if (pulsaOn) {
                    NetWorthRow("Saldo Bisnis Pulsa", businessBalance, privacy)
                }
                if (investOn) {
                    NetWorthRow("Nilai Pasar Investasi", investMarketValue, privacy)
                }
                NetWorthRow("Sisa Piutang", totalPiutang, privacy)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Kewajiban",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = semantic.expense
                )
                NetWorthRow("Total Sisa Hutang", -totalHutang, privacy, highlightColor = semantic.expense)
                Spacer(Modifier.height(4.dp))
                HorizontalDivider()
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Aset − Kewajiban", style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold))
                    PrivacyAmountText(
                        amount = netWorth,
                        isPrivacyEnabled = privacy,
                        style = MoneySmallStyle.copy(fontWeight = FontWeight.Bold),
                        color = if (netWorth >= 0L) semantic.income else semantic.expense
                    )
                }
            }
        }
    }
}

@Composable
private fun NetWorthRow(
    label: String,
    amount: Long,
    privacy: Boolean,
    highlightColor: Color? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        PrivacyAmountText(
            amount = amount,
            isPrivacyEnabled = privacy,
            style = MoneySmallStyle,
            color = highlightColor ?: MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
fun CashflowMapCard(
    state: MainUiState,
    privacy: Boolean,
    modifier: Modifier = Modifier
) {
    val semantic = LocalSemanticColors.current

    val pulsaOn = state.prefs.modulePulsaEnabled
    val piutang = state.finance.debts
        .filter { it.direction == DebtDirection.PIUTANG }
        .sumOf { (it.principalAmount - it.paidAmount).coerceAtLeast(0L) }
        .coerceAtLeast(0L)
    val bisnis = if (pulsaOn) state.finance.balances.businessBalance.coerceAtLeast(0L) else 0L
    val pribadi = state.finance.balances.personalBalance.coerceAtLeast(0L)
    val total = (piutang + bisnis + pribadi).coerceAtLeast(0L)

    val piutangPct = if (total > 0L) ((piutang * 100.0) / total).roundToInt() else 0
    val bisnisPct = if (total > 0L) ((bisnis * 100.0) / total).roundToInt() else 0
    val pribadiPct = if (total > 0L) (100 - piutangPct - bisnisPct).coerceAtLeast(0) else 0

    val piutangColor = semantic.expense
    val bisnisColor = semantic.business
    val pribadiColor = semantic.income

    LedgerCard(
        modifier = modifier.testTag("cashflow_map_card"),
        contentPadding = PaddingValues(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Outlined.PieChart,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "Peta Alokasi Uang (Cashflow Map)",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
            )
        }
        Spacer(Modifier.height(10.dp))

        if (total <= 0L) {
            Text(
                text = "Belum ada saldo aktif atau piutang untuk dipetakan.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            // Stacked proportional bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(12.dp)
                    .clip(RoundedCornerShape(6.dp))
            ) {
                if (piutang > 0L) {
                    Box(
                        modifier = Modifier
                            .weight(piutang.toFloat())
                            .height(12.dp)
                            .background(piutangColor)
                    )
                }
                if (bisnis > 0L) {
                    Box(
                        modifier = Modifier
                            .weight(bisnis.toFloat())
                            .height(12.dp)
                            .background(bisnisColor)
                    )
                }
                if (pribadi > 0L) {
                    Box(
                        modifier = Modifier
                            .weight(pribadi.toFloat())
                            .height(12.dp)
                            .background(pribadiColor)
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            AllocationLegendRow(
                dotColor = pribadiColor,
                label = "Bebas / Dana Darurat (Pribadi)",
                percent = pribadiPct,
                amount = pribadi,
                privacy = privacy
            )
            if (pulsaOn) {
                Spacer(Modifier.height(6.dp))
                AllocationLegendRow(
                    dotColor = bisnisColor,
                    label = "Siap Putar (Bisnis Pulsa)",
                    percent = bisnisPct,
                    amount = bisnis,
                    privacy = privacy
                )
            }
            Spacer(Modifier.height(6.dp))
            AllocationLegendRow(
                dotColor = piutangColor,
                label = "Nyangkut di Piutang",
                percent = piutangPct,
                amount = piutang,
                privacy = privacy
            )
        }
    }
}

@Composable
private fun AllocationLegendRow(
    dotColor: Color,
    label: String,
    percent: Int,
    amount: Long,
    privacy: Boolean
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = "$percent% • ${formatRupiah(amount, privacy)}",
            style = MoneySmallStyle.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
fun NotificationDraftBannerCard(
    drafts: List<NotificationTxDraftEntity>,
    onReviewDraft: (NotificationTxDraftEntity) -> Unit,
    onDismissDraft: (NotificationTxDraftEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    if (drafts.isEmpty()) return
    val top = drafts.first()
    val semantic = LocalSemanticColors.current
    val isIncome = top.suggestedType == "PEMASUKAN"

    LedgerCard(
        modifier = modifier.testTag("home_notif_draft_banner"),
        containerColor = MaterialTheme.colorScheme.secondaryContainer,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(
                    imageVector = Icons.Outlined.NotificationsActive,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Draf Transaksi Terdeteksi (${drafts.size})",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
            IconButton(onClick = { onDismissDraft(top) }) {
                Icon(Icons.Outlined.Close, contentDescription = "Abaikan draf", modifier = Modifier.size(18.dp))
            }
        }
        Text(
            text = top.suggestedTitle,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = "${if (isIncome) "Uang Masuk" else "Uang Keluar"} • ${formatRupiah(top.amount)} (${top.sourceAppName})",
            style = MoneySmallStyle.copy(fontWeight = FontWeight.Bold),
            color = if (isIncome) semantic.income else semantic.expense
        )
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = { onReviewDraft(top) },
            modifier = Modifier.fillMaxWidth().testTag("review_draft_btn_${top.id}")
        ) {
            Text("Tinjau & Simpan")
        }
    }
}
