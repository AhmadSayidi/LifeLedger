package com.example.ui.finance

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.model.DebtDirection
import com.example.core.model.DebtStatus
import com.example.core.util.WhatsAppHelper
import com.example.core.util.formatDateOnly
import com.example.core.util.formatRupiah
import com.example.core.util.sanitizeIndonesianPhone
import com.example.data.local.entity.DebtEntity
import com.example.data.local.entity.PulsaTransactionEntity
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.LedgerCard
import com.example.ui.theme.LocalSemanticColors
import com.example.ui.theme.MoneyMediumStyle
import java.net.URLEncoder

data class CollectiveBonItem(
    val sourceLabel: String, // "Piutang" or "Bon Pulsa"
    val dateMillis: Long,
    val description: String,
    val amount: Long
)

data class CollectiveBonGroup(
    val key: String,
    val displayName: String,
    val phoneNumber: String,
    val totalAmount: Long,
    val items: List<CollectiveBonItem>
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CollectiveBonSheet(
    debts: List<DebtEntity>,
    pulsaTransactions: List<PulsaTransactionEntity>,
    onShowToast: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val semantic = LocalSemanticColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val groups = remember(debts, pulsaTransactions) {
        buildCollectiveBonGroups(debts, pulsaTransactions)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Rekap Bon Kolektif per Orang",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )
            Text(
                text = "Menggabungkan semua Piutang belum lunas dan bon/pending Bisnis Pulsa atas nama atau nomor HP yang sama.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (groups.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Outlined.ReceiptLong,
                    title = "Tidak ada bon tertunda",
                    subtitle = "Semua piutang dan transaksi pulsa sudah lunas."
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 460.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(groups, key = { it.key }) { group ->
                        val recapText = remember(group) { formatCollectiveBonMessage(group) }
                        LedgerCard(contentPadding = PaddingValues(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(group.displayName, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                    if (group.phoneNumber.isNotBlank()) {
                                        Text(group.phoneNumber, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Text("${group.items.size} catatan belum lunas", style = MaterialTheme.typography.labelSmall, color = semantic.expense)
                                }
                                Text(
                                    text = formatRupiah(group.totalAmount),
                                    style = MoneyMediumStyle.copy(fontWeight = FontWeight.Bold),
                                    color = semantic.expense
                                )
                            }

                            Spacer(Modifier.height(8.dp))
                            HorizontalDivider()
                            Spacer(Modifier.height(6.dp))

                            group.items.sortedBy { it.dateMillis }.forEach { item ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "${formatDateOnly(item.dateMillis)} • ${item.description}",
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                                    )
                                    Text(
                                        text = formatRupiah(item.amount),
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium)
                                    )
                                }
                            }

                            Spacer(Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilledTonalButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(recapText))
                                        onShowToast("Rekap bon ${group.displayName} disalin.")
                                    },
                                    modifier = Modifier.weight(1f).testTag("bon_copy_btn_${group.key}")
                                ) {
                                    Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Salin Teks")
                                }
                                Button(
                                    onClick = {
                                        val waDigits = WhatsAppHelper.toWaMeDigits(group.phoneNumber)
                                        val encoded = URLEncoder.encode(recapText, "UTF-8")
                                        val url = if (waDigits.isNotBlank()) "https://wa.me/$waDigits?text=$encoded"
                                        else "https://wa.me/?text=$encoded"
                                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        }
                                        try {
                                            context.startActivity(intent)
                                        } catch (_: ActivityNotFoundException) {
                                            onShowToast("Aplikasi WhatsApp tidak ditemukan.")
                                        }
                                    },
                                    modifier = Modifier.weight(1f).testTag("bon_wa_btn_${group.key}")
                                ) {
                                    Icon(Icons.AutoMirrored.Outlined.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("WhatsApp")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun buildCollectiveBonGroups(
    debts: List<DebtEntity>,
    pulsaTransactions: List<PulsaTransactionEntity>
): List<CollectiveBonGroup> {
    data class MutableGroup(
        var displayName: String,
        var phoneNumber: String,
        val items: MutableList<CollectiveBonItem> = mutableListOf()
    )

    val map = mutableMapOf<String, MutableGroup>()

    fun resolveKey(name: String, phone: String): String {
        val cleanPhone = sanitizeIndonesianPhone(phone)
        return if (cleanPhone.isNotBlank()) "ph:$cleanPhone"
        else "nm:${name.trim().lowercase().ifBlank { "tanpa_nama" }}"
    }

    debts.filter {
        it.direction == DebtDirection.PIUTANG &&
            it.status != DebtStatus.LUNAS &&
            (it.principalAmount - it.paidAmount) > 0L
    }.forEach { d ->
        val rem = (d.principalAmount - d.paidAmount).coerceAtLeast(0L)
        val key = resolveKey(d.personName, d.phoneNumber)
        val g = map.getOrPut(key) { MutableGroup(d.personName, sanitizeIndonesianPhone(d.phoneNumber)) }
        if (g.phoneNumber.isBlank() && d.phoneNumber.isNotBlank()) g.phoneNumber = sanitizeIndonesianPhone(d.phoneNumber)
        g.items.add(
            CollectiveBonItem(
                sourceLabel = "Piutang",
                dateMillis = d.createdAt,
                description = if (d.note.isNotBlank()) "Piutang (${d.note.take(24)})" else "Catatan Piutang",
                amount = rem
            )
        )
    }

    val bonKeywords = listOf("bon", "hutang", "tempo", "piutang", "ngutang", "nanti", "belum")
    pulsaTransactions.filter { p ->
        val lowerPay = p.paymentMethod.lowercase()
        val isFailed = p.status.equals("Gagal", ignoreCase = true)
        !isFailed && (bonKeywords.any { lowerPay.contains(it) } || p.status.equals("Pending", ignoreCase = true))
    }.forEach { p ->
        val labelName = p.customerId.ifBlank { p.phoneNumber.ifBlank { "Pelanggan Pulsa" } }
        val key = resolveKey(labelName, p.phoneNumber)
        val g = map.getOrPut(key) { MutableGroup(labelName, sanitizeIndonesianPhone(p.phoneNumber)) }
        if (g.phoneNumber.isBlank() && p.phoneNumber.isNotBlank()) g.phoneNumber = sanitizeIndonesianPhone(p.phoneNumber)
        g.items.add(
            CollectiveBonItem(
                sourceLabel = "Bon Pulsa",
                dateMillis = p.transactionDate,
                description = "${p.product} ${p.nominal}".trim(),
                amount = p.price
            )
        )
    }

    return map.entries.map { (key, g) ->
        CollectiveBonGroup(
            key = key,
            displayName = g.displayName,
            phoneNumber = g.phoneNumber,
            totalAmount = g.items.sumOf { it.amount },
            items = g.items
        )
    }.sortedByDescending { it.totalAmount }
}

private fun formatCollectiveBonMessage(group: CollectiveBonGroup): String = buildString {
    append("Halo ${group.displayName}, berikut rekap tagihan/bon yang belum lunas:\n")
    group.items.sortedBy { it.dateMillis }.forEachIndexed { idx, item ->
        append("${idx + 1}. ${formatDateOnly(item.dateMillis)} - ${item.description}: ${formatRupiah(item.amount)}\n")
    }
    append("\nTotal: ${formatRupiah(group.totalAmount)}\n")
    append("Terima kasih ya!")
}
