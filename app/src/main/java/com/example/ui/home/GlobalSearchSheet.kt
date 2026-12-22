package com.example.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Handshake
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.util.formatDateOnly
import com.example.core.util.formatRupiah
import com.example.core.util.isoDateToShort
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.IconCircleBadge
import com.example.ui.components.LedgerCard
import com.example.ui.components.SectionHeader
import com.example.ui.state.MainUiState
import com.example.ui.theme.LocalSemanticColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlobalSearchSheet(
    state: MainUiState,
    onJumpFinance: (Int) -> Unit,
    onJumpJournal: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val semantic = LocalSemanticColors.current
    val privacy = state.prefs.isPrivacyEnabled
    var query by remember { mutableStateOf("") }

    val accountMap = remember(state.finance.accounts) { state.finance.accounts.associateBy { it.id } }
    val categoryMap = remember(state.finance.categories) { state.finance.categories.associateBy { it.id } }
    val q = query.trim().lowercase()

    val matchedDebts = remember(q, state.finance.debts) {
        if (q.length < 2) emptyList()
        else state.finance.debts.filter {
            it.personName.lowercase().contains(q) ||
                it.phoneNumber.lowercase().contains(q) ||
                it.note.lowercase().contains(q) ||
                it.direction.label.lowercase().contains(q)
        }.take(8)
    }
    val matchedPulsa = remember(q, state.finance.pulsaTransactions) {
        if (q.length < 2) emptyList()
        else state.finance.pulsaTransactions.filter {
            it.product.lowercase().contains(q) ||
                it.provider.lowercase().contains(q) ||
                it.phoneNumber.lowercase().contains(q) ||
                it.customerId.lowercase().contains(q) ||
                it.externalId.lowercase().contains(q) ||
                it.nominal.lowercase().contains(q)
        }.take(8)
    }
    val matchedTx = remember(q, state.finance.transactions, accountMap, categoryMap) {
        if (q.length < 2) emptyList()
        else state.finance.transactions.filter { tx ->
            tx.title.lowercase().contains(q) ||
                tx.note.lowercase().contains(q) ||
                tx.transferLabel.label.lowercase().contains(q) ||
                (accountMap[tx.accountId]?.name?.lowercase()?.contains(q) == true) ||
                (tx.toAccountId?.let { accountMap[it]?.name?.lowercase()?.contains(q) } == true) ||
                (tx.categoryId?.let { categoryMap[it]?.name?.lowercase()?.contains(q) } == true)
        }.take(8)
    }
    val matchedJournals = remember(q, state.life.journals) {
        if (q.length < 2) emptyList()
        else state.life.journals.filter {
            it.title.lowercase().contains(q) ||
                it.content.lowercase().contains(q) ||
                it.gratitudeNote.lowercase().contains(q) ||
                it.tags.lowercase().contains(q) ||
                it.entryDate.contains(q)
        }.take(8)
    }

    val totalMatches = matchedDebts.size + matchedPulsa.size + matchedTx.size + matchedJournals.size

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Pencarian Global", style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Cari nama, nomor HP, produk pulsa, transaksi, jurnal...") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Outlined.Close, contentDescription = "Bersihkan pencarian")
                        }
                    }
                },
                singleLine = true,
                shape = MaterialTheme.shapes.large,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("global_search_input")
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 180.dp, max = 460.dp),
                contentPadding = PaddingValues(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (q.length < 2) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Outlined.Search,
                            title = "Ketik minimal 2 karakter",
                            subtitle = "Mencari lintas Hutang/Piutang, Bisnis Pulsa, Transaksi, dan Jurnal."
                        )
                    }
                } else if (totalMatches == 0) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Outlined.Search,
                            title = "Tidak ditemukan hasil",
                            subtitle = "Tidak ada data yang cocok dengan \"$query\"."
                        )
                    }
                } else {
                    if (matchedDebts.isNotEmpty()) {
                        item { SectionHeader(title = "Hutang / Piutang (${matchedDebts.size})") }
                        items(matchedDebts, key = { "gs_debt_${it.id}" }) { debt ->
                            val remaining = (debt.principalAmount - debt.paidAmount).coerceAtLeast(0L)
                            LedgerCard(
                                onClick = {
                                    onDismiss()
                                    onJumpFinance(3)
                                },
                                contentPadding = PaddingValues(12.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconCircleBadge(
                                        icon = Icons.Outlined.Handshake,
                                        tint = semantic.transfer,
                                        containerColor = semantic.transferContainer,
                                        size = 38.dp,
                                        iconSize = 18.dp
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(debt.personName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            buildString {
                                                append(debt.direction.label)
                                                if (debt.phoneNumber.isNotBlank()) append(" • ${debt.phoneNumber}")
                                                append(" • ${debt.status.label}")
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(formatRupiah(remaining, privacy), style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }

                    if (matchedPulsa.isNotEmpty()) {
                        item { SectionHeader(title = "Bisnis Pulsa (${matchedPulsa.size})") }
                        items(matchedPulsa, key = { "gs_pulsa_${it.id}" }) { row ->
                            LedgerCard(
                                onClick = {
                                    onDismiss()
                                    onJumpFinance(1)
                                },
                                contentPadding = PaddingValues(12.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconCircleBadge(
                                        icon = Icons.Outlined.PhoneAndroid,
                                        tint = semantic.business,
                                        containerColor = semantic.businessContainer,
                                        size = 38.dp,
                                        iconSize = 18.dp
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${row.product} (${row.nominal})", style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            buildString {
                                                append(row.provider)
                                                if (row.phoneNumber.isNotBlank()) append(" • ${row.phoneNumber}")
                                                else if (row.customerId.isNotBlank()) append(" • ${row.customerId}")
                                                append(" • ${row.status}")
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(formatRupiah(row.price, privacy), style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }

                    if (matchedTx.isNotEmpty()) {
                        item { SectionHeader(title = "Transaksi (${matchedTx.size})") }
                        items(matchedTx, key = { "gs_tx_${it.id}" }) { tx ->
                            LedgerCard(
                                onClick = {
                                    onDismiss()
                                    onJumpFinance(0)
                                },
                                contentPadding = PaddingValues(12.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconCircleBadge(
                                        icon = Icons.Outlined.ReceiptLong,
                                        tint = MaterialTheme.colorScheme.primary,
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        size = 38.dp,
                                        iconSize = 18.dp
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(tx.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            "${tx.type.label} • ${accountMap[tx.accountId]?.name ?: "Rekening"} • ${formatDateOnly(tx.occurredAt)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(formatRupiah(tx.amount, privacy), style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }

                    if (matchedJournals.isNotEmpty()) {
                        item { SectionHeader(title = "Jurnal (${matchedJournals.size})") }
                        items(matchedJournals, key = { "gs_j_${it.id}" }) { entry ->
                            LedgerCard(
                                onClick = {
                                    onDismiss()
                                    onJumpJournal()
                                },
                                contentPadding = PaddingValues(12.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconCircleBadge(
                                        icon = Icons.Outlined.Book,
                                        tint = MaterialTheme.colorScheme.secondary,
                                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                        size = 38.dp,
                                        iconSize = 18.dp
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(entry.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            "${isoDateToShort(entry.entryDate)} • ${entry.content}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}
