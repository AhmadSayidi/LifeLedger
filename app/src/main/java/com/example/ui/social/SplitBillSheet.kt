package com.example.ui.social

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.util.formatRupiah
import com.example.data.local.entity.AccountEntity
import com.example.data.social.RemoteFriendEntry
import com.example.data.social.RemoteSplitBill
import com.example.data.social.SocialConstants
import com.example.ui.components.LedgerCard
import com.example.ui.components.StatusPill

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CreateSplitBillDialog(
    currentUid: String,
    currentDisplayName: String,
    friends: List<RemoteFriendEntry>,
    preselectedFriendUid: String? = null,
    onSubmit: (
        title: String,
        subtotal: Long,
        taxOrFee: Long,
        splitMethod: String,
        participantsWithShares: Map<String, Pair<String, Long>>
    ) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf("") }
    var subtotalText by remember { mutableStateOf("") }
    var taxText by remember { mutableStateOf("") }
    var splitMethod by remember { mutableStateOf(SocialConstants.SPLIT_EVEN) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val selectedFriends = remember {
        mutableStateMapOf<String, Boolean>().apply {
            friends.forEach { put(it.friendUid, it.friendUid == preselectedFriendUid) }
        }
    }
    val customShares = remember { mutableStateMapOf<String, String>() }

    val subtotal = subtotalText.filter { it.isDigit() }.toLongOrNull() ?: 0L
    val taxOrFee = taxText.filter { it.isDigit() }.toLongOrNull() ?: 0L
    val total = subtotal + taxOrFee

    val chosenFriendEntries = friends.filter { selectedFriends[it.friendUid] == true }
    val participantCount = 1 + chosenFriendEntries.size

    val evenShares: Map<String, Long> = remember(total, chosenFriendEntries.map { it.friendUid }, currentUid) {
        if (participantCount <= 0 || total <= 0L) emptyMap()
        else {
            val base = total / participantCount
            val remainder = total % participantCount
            val map = mutableMapOf<String, Long>()
            map[currentUid] = base + remainder
            chosenFriendEntries.forEach { map[it.friendUid] = base }
            map
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Buat Split Bill") },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Otomatis mencatat Piutang lokal untuk setiap teman yang belum bayar.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(100); errorText = null },
                    label = { Text("Judul patungan") },
                    placeholder = { Text("Contoh: Makan Malam Bareng") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("split_bill_title_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = subtotalText,
                        onValueChange = { subtotalText = it.filter { c -> c.isDigit() }.take(9); errorText = null },
                        label = { Text("Total (Rp)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("split_bill_subtotal_input")
                    )
                    OutlinedTextField(
                        value = taxText,
                        onValueChange = { taxText = it.filter { c -> c.isDigit() }.take(8); errorText = null },
                        label = { Text("Pajak/Ongkir") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("split_bill_tax_input")
                    )
                }
                Text(
                    text = "Grand Total: ${formatRupiah(total)}",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                )

                Text("Pilih Teman (${chosenFriendEntries.size} dipilih)", style = MaterialTheme.typography.labelLarge)
                if (friends.isEmpty()) {
                    Text(
                        text = "Belum ada teman terhubung. Tambahkan teman dulu dengan Kode Teman.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                } else {
                    friends.forEach { friend ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = selectedFriends[friend.friendUid] == true,
                                onCheckedChange = { checked ->
                                    selectedFriends[friend.friendUid] = checked
                                    errorText = null
                                }
                            )
                            Text(
                                text = "${friend.displayName} (${friend.friendCode})",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = splitMethod == SocialConstants.SPLIT_EVEN,
                        onClick = { splitMethod = SocialConstants.SPLIT_EVEN; errorText = null },
                        label = { Text("Bagi Rata") }
                    )
                    FilterChip(
                        selected = splitMethod == SocialConstants.SPLIT_CUSTOM,
                        onClick = { splitMethod = SocialConstants.SPLIT_CUSTOM; errorText = null },
                        label = { Text("Nominal Custom") }
                    )
                }

                if (chosenFriendEntries.isNotEmpty() && total > 0L) {
                    HorizontalDivider()
                    if (splitMethod == SocialConstants.SPLIT_EVEN) {
                        Text(
                            text = "Kamu (penalangi): ${formatRupiah(evenShares[currentUid] ?: 0L)}",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                        chosenFriendEntries.forEach { f ->
                            Text(
                                text = "${f.displayName}: ${formatRupiah(evenShares[f.friendUid] ?: 0L)}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    } else {
                        OutlinedTextField(
                            value = customShares[currentUid] ?: (evenShares[currentUid]?.toString() ?: ""),
                            onValueChange = { customShares[currentUid] = it.filter { c -> c.isDigit() }.take(9); errorText = null },
                            label = { Text("Porsi Kamu (Rp)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        chosenFriendEntries.forEach { f ->
                            OutlinedTextField(
                                value = customShares[f.friendUid] ?: (evenShares[f.friendUid]?.toString() ?: ""),
                                onValueChange = { customShares[f.friendUid] = it.filter { c -> c.isDigit() }.take(9); errorText = null },
                                label = { Text("Porsi ${f.displayName} (Rp)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                errorText?.let { err ->
                    Text(err, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanTitle = title.trim()
                    if (cleanTitle.isEmpty()) {
                        errorText = "Masukkan judul patungan."
                        return@Button
                    }
                    if (subtotal <= 0L) {
                        errorText = "Total tagihan harus lebih dari 0."
                        return@Button
                    }
                    if (chosenFriendEntries.isEmpty()) {
                        errorText = "Pilih minimal 1 teman."
                        return@Button
                    }
                    val resultMap = mutableMapOf<String, Pair<String, Long>>()
                    if (splitMethod == SocialConstants.SPLIT_EVEN) {
                        resultMap[currentUid] = currentDisplayName.ifBlank { "Kamu" } to (evenShares[currentUid] ?: 0L)
                        chosenFriendEntries.forEach { f ->
                            resultMap[f.friendUid] = f.displayName to (evenShares[f.friendUid] ?: 0L)
                        }
                    } else {
                        val myAmt = (customShares[currentUid] ?: evenShares[currentUid]?.toString() ?: "0").toLongOrNull() ?: 0L
                        resultMap[currentUid] = currentDisplayName.ifBlank { "Kamu" } to myAmt
                        chosenFriendEntries.forEach { f ->
                            val amt = (customShares[f.friendUid] ?: evenShares[f.friendUid]?.toString() ?: "0").toLongOrNull() ?: 0L
                            resultMap[f.friendUid] = f.displayName to amt
                        }
                        val sum = resultMap.values.sumOf { it.second }
                        if (sum != total) {
                            errorText = "Total porsi (${formatRupiah(sum)}) harus sama dengan Grand Total (${formatRupiah(total)})."
                            return@Button
                        }
                    }
                    onSubmit(cleanTitle, subtotal, taxOrFee, splitMethod, resultMap)
                },
                modifier = Modifier.testTag("split_bill_submit_btn")
            ) {
                Text("Buat & Bagikan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SplitBillCard(
    bill: RemoteSplitBill,
    currentUid: String,
    accounts: List<AccountEntity>,
    onMarkWaitingPaid: () -> Unit,
    onConfirmParticipantPaid: (participantUid: String, receiveAccountId: Long?) -> Unit,
    onShareWhatsApp: () -> Unit,
    onDeleteBill: (() -> Unit)? = null
) {
    val isCreator = bill.creatorUid == currentUid
    val isSettled = bill.overallStatus == SocialConstants.BILL_SETTLED
    var confirmTargetUid by remember { mutableStateOf<String?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    LedgerCard(
        containerColor = if (isSettled) MaterialTheme.colorScheme.surfaceContainerLow
        else MaterialTheme.colorScheme.surfaceContainerLowest
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ReceiptLong,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column {
                        Text(
                            text = bill.title,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = if (isCreator) "Kamu menalangi • ${formatRupiah(bill.totalAmount)}"
                            else "Ditalangi ${bill.creatorName} • ${formatRupiah(bill.totalAmount)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    StatusPill(
                        text = if (isSettled) "Lunas" else "Aktif",
                        textColor = if (isSettled) Color(0xFF145A32) else MaterialTheme.colorScheme.onPrimaryContainer,
                        containerColor = if (isSettled) Color(0xFFD4EFDF) else MaterialTheme.colorScheme.primaryContainer
                    )
                    if (isCreator && onDeleteBill != null) {
                        IconButton(
                            onClick = { showDeleteConfirm = true },
                            modifier = Modifier.testTag("split_bill_delete_btn_${bill.billId}")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = "Hapus Split Bill",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            if (bill.taxOrFeeAmount > 0L) {
                Text(
                    text = "Subtotal ${formatRupiah(bill.subtotalAmount)} + Pajak/Ongkir ${formatRupiah(bill.taxOrFeeAmount)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            HorizontalDivider()

            bill.participantUids.forEach { pUid ->
                val name = bill.participantNames[pUid] ?: "Teman"
                val share = bill.shares[pUid] ?: 0L
                val status = bill.participantStatuses[pUid] ?: SocialConstants.STATUS_UNPAID
                val isSelf = pUid == currentUid

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isSelf) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                    else MaterialTheme.colorScheme.surfaceContainerLow,
                    border = if (isSelf) BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)) else null,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isSelf) "$name (Kamu)" else name,
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold)
                                )
                                Text(
                                    text = formatRupiah(share),
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            StatusPill(
                                text = SocialConstants.statusLabel(status),
                                textColor = when (status) {
                                    SocialConstants.STATUS_PAID -> Color(0xFF145A32)
                                    SocialConstants.STATUS_WAITING -> Color(0xFF7D5A00)
                                    else -> MaterialTheme.colorScheme.onErrorContainer
                                },
                                containerColor = when (status) {
                                    SocialConstants.STATUS_PAID -> Color(0xFFD4EFDF)
                                    SocialConstants.STATUS_WAITING -> Color(0xFFFFF3CD)
                                    else -> MaterialTheme.colorScheme.errorContainer
                                }
                            )
                        }

                        if (!isCreator && isSelf && status == SocialConstants.STATUS_UNPAID && !isSettled) {
                            Button(
                                onClick = onMarkWaitingPaid,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier.fillMaxWidth().testTag("split_bill_mark_paid_btn")
                            ) {
                                Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Tandai Sudah Bayar")
                            }
                        }

                        if (isCreator && !isSelf && status != SocialConstants.STATUS_PAID && !isSettled) {
                            Button(
                                onClick = { confirmTargetUid = pUid },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier.fillMaxWidth().testTag("split_bill_confirm_paid_btn")
                            ) {
                                Icon(Icons.Outlined.AccountBalanceWallet, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    if (status == SocialConstants.STATUS_WAITING) "Konfirmasi Lunas (Menunggu)"
                                    else "Konfirmasi Lunas"
                                )
                            }
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = onShareWhatsApp,
                modifier = Modifier.fillMaxWidth().testTag("split_bill_share_wa_btn")
            ) {
                Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Bagikan ke WhatsApp")
            }
        }
    }

    confirmTargetUid?.let { targetUid ->
        val targetName = bill.participantNames[targetUid] ?: "Teman"
        val targetAmount = bill.shares[targetUid] ?: 0L
        var selectedAccountId by remember { mutableStateOf(accounts.firstOrNull()?.id) }

        AlertDialog(
            onDismissRequest = { confirmTargetUid = null },
            title = { Text("Konfirmasi Lunas") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Konfirmasi pembayaran ${formatRupiah(targetAmount)} dari $targetName. Piutang lokal akan otomatis lunas & saldo rekening penerima bertambah.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text("Pilih Rekening Penerima:", style = MaterialTheme.typography.labelLarge)
                    if (accounts.isEmpty()) {
                        Text(
                            "Tidak ada rekening aktif. Piutang tetap ditandai lunas.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            accounts.forEach { acc ->
                                FilterChip(
                                    selected = selectedAccountId == acc.id,
                                    onClick = { selectedAccountId = acc.id },
                                    label = { Text(acc.name) }
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onConfirmParticipantPaid(targetUid, selectedAccountId)
                        confirmTargetUid = null
                    }
                ) { Text("Konfirmasi Lunas") }
            },
            dismissButton = {
                TextButton(onClick = { confirmTargetUid = null }) { Text("Batal") }
            }
        )
    }

    if (showDeleteConfirm && onDeleteBill != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Hapus Split Bill?") },
            text = {
                Text(
                    text = "Split Bill \"${bill.title}\" akan dihapus permanen dari daftar untuk semua peserta.",
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteBill()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("split_bill_delete_confirm_btn")
                ) {
                    Text("Hapus")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Batal") }
            }
        )
    }
}
