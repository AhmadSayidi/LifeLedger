package com.example.ui.social

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.HourglassTop
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.util.formatRupiah
import com.example.data.local.entity.AccountEntity
import com.example.data.social.RemoteChatMessage
import com.example.data.social.RemoteFriendEntry
import com.example.data.social.SocialConstants

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransferSaldoBottomSheet(
    friends: List<RemoteFriendEntry>,
    accounts: List<AccountEntity>,
    preselectedFriend: RemoteFriendEntry? = null,
    onSubmitTransfer: (
        friend: RemoteFriendEntry,
        amount: Long,
        sourceAccount: AccountEntity?,
        note: String
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedFriendUid by remember(preselectedFriend, friends) {
        mutableStateOf(preselectedFriend?.friendUid ?: friends.firstOrNull()?.friendUid.orEmpty())
    }
    var amountText by remember { mutableStateOf("") }
    var selectedAccountId by remember(accounts) {
        mutableStateOf(accounts.firstOrNull()?.id)
    }
    var noteDraft by remember { mutableStateOf("") }

    val parsedAmount = amountText.filter { it.isDigit() }.toLongOrNull() ?: 0L
    val targetFriend = preselectedFriend ?: friends.firstOrNull { it.friendUid == selectedFriendUid }
    val selectedAccount = accounts.firstOrNull { it.id == selectedAccountId }
    val quickAmounts = listOf(10_000L, 25_000L, 50_000L, 100_000L)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFCCFBF1)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.SwapHoriz,
                        contentDescription = null,
                        tint = Color(0xFF0F766E),
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column {
                    Text(
                        text = "Transfer Saldo ke Teman",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "Pencatatan tersinkron: Pengeluaran di kamu & Pemasukan di teman setelah diterima.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (preselectedFriend == null) {
                Text(
                    text = "Pilih Teman",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (friends.isEmpty()) {
                    Text(
                        text = "Belum ada teman yang diterima.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        friends.forEach { friend ->
                            FilterChip(
                                selected = selectedFriendUid == friend.friendUid,
                                onClick = { selectedFriendUid = friend.friendUid },
                                label = { Text(friend.displayName.ifBlank { friend.friendCode }, maxLines = 1) }
                            )
                        }
                    }
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = (preselectedFriend.displayName.firstOrNull() ?: 'T').uppercase(),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        Column {
                            Text(
                                text = "Penerima",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = preselectedFriend.displayName.ifBlank { preselectedFriend.friendCode },
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = amountText,
                onValueChange = { raw -> amountText = raw.filter { it.isDigit() }.take(10) },
                label = { Text("Nominal (Rp)") },
                prefix = { Text("Rp ") },
                supportingText = {
                    if (parsedAmount > 0L) Text(formatRupiah(parsedAmount))
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("transfer_amount_input")
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                quickAmounts.forEach { preset ->
                    FilterChip(
                        selected = parsedAmount == preset,
                        onClick = { amountText = preset.toString() },
                        label = { Text(formatRupiah(preset), style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }

            if (accounts.isNotEmpty()) {
                Text(
                    text = "Rekening / Dompet Asal (opsional)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    accounts.forEach { acc ->
                        FilterChip(
                            selected = selectedAccountId == acc.id,
                            onClick = { selectedAccountId = if (selectedAccountId == acc.id) null else acc.id },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.AccountBalanceWallet,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = acc.name,
                                    maxLines = 1,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = noteDraft,
                onValueChange = { noteDraft = it.take(120) },
                label = { Text("Catatan (contoh: Bayar makan / Patungan)") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("transfer_note_input")
            )

            Button(
                onClick = {
                    val friend = targetFriend ?: return@Button
                    if (parsedAmount > 0L) {
                        onSubmitTransfer(friend, parsedAmount, selectedAccount, noteDraft.trim())
                    }
                },
                enabled = targetFriend != null && parsedAmount > 0L,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("transfer_submit_btn")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.Send,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    if (parsedAmount > 0L) "Kirim Transfer ${formatRupiah(parsedAmount)}"
                    else "Kirim Transfer Saldo"
                )
            }
        }
    }
}

@Composable
fun AcceptTransferAccountDialog(
    message: RemoteChatMessage,
    accounts: List<AccountEntity>,
    onConfirmAccept: (AccountEntity?) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedAccountId by remember(accounts) { mutableStateOf(accounts.firstOrNull()?.id) }
    val amount = message.transferAmount ?: 0L

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Terima Saldo?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Terima catatan transfer sebesar ${formatRupiah(amount)} dari ${message.senderName.ifBlank { "Teman" }}? Ini otomatis dicatat sebagai Pemasukan di keuanganmu dan Pengeluaran di pengirim.",
                    style = MaterialTheme.typography.bodySmall
                )
                if (accounts.isNotEmpty()) {
                    Text(
                        text = "Simpan ke rekening / dompet:",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        accounts.forEach { acc ->
                            FilterChip(
                                selected = selectedAccountId == acc.id,
                                onClick = { selectedAccountId = acc.id },
                                label = { Text(acc.name, maxLines = 1) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmAccept(accounts.firstOrNull { it.id == selectedAccountId }) },
                modifier = Modifier.testTag("transfer_accept_confirm_btn")
            ) {
                Text("Terima Saldo")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@Composable
fun TransferMessageCardContent(
    message: RemoteChatMessage,
    isMine: Boolean,
    onClickAccept: () -> Unit,
    onClickDecline: () -> Unit
) {
    val status = message.transferStatus ?: SocialConstants.TRANSFER_PENDING
    val amount = message.transferAmount ?: 0L
    val isPending = status == SocialConstants.TRANSFER_PENDING
    val isAccepted = status == SocialConstants.TRANSFER_ACCEPTED
    val isDeclined = status == SocialConstants.TRANSFER_DECLINED

    val accentColor = when {
        isAccepted -> Color(0xFF0F766E)
        isDeclined -> Color(0xFFDC2626)
        else -> Color(0xFFB45309)
    }
    val containerColor = when {
        isAccepted -> Color(0xFFCCFBF1)
        isDeclined -> Color(0xFFFEE2E2)
        else -> Color(0xFFFEF3C7)
    }
    val statusLabel = when {
        isAccepted -> if (isMine) "Diterima • Tercatat Pengeluaran" else "Diterima • Tercatat Pemasukan"
        isDeclined -> "Ditolak"
        isMine -> "Terkirim • Menunggu Konfirmasi"
        else -> "Menunggu Konfirmasimu"
    }
    val statusIcon = when {
        isAccepted -> Icons.Outlined.CheckCircle
        isDeclined -> Icons.Outlined.Close
        else -> Icons.Outlined.HourglassTop
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(containerColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.SwapHoriz,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isMine) "Transfer Saldo Terkirim" else "Transfer dari ${message.senderName.ifBlank { "Teman" }}",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = accentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = formatRupiah(amount),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                    color = Color(0xFF18181B)
                )
            }
        }

        if (message.text.isNotBlank()) {
            Text(
                text = message.text,
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFF3F3F46),
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (!message.transferAccountName.isNullOrBlank()) {
            Text(
                text = "Dompet pengirim: ${message.transferAccountName}",
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF71717A),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Surface(
            shape = RoundedCornerShape(10.dp),
            color = containerColor.copy(alpha = 0.85f)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = statusIcon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = statusLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = accentColor
                )
            }
        }

        if (!isMine && isPending) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onClickDecline,
                    modifier = Modifier
                        .weight(0.38f)
                        .height(48.dp)
                        .testTag("transfer_decline_btn")
                ) {
                    Text("Tolak", maxLines = 1)
                }
                Button(
                    onClick = onClickAccept,
                    modifier = Modifier
                        .weight(0.62f)
                        .height(48.dp)
                        .testTag("transfer_accept_btn")
                ) {
                    Text("Terima Saldo", maxLines = 1)
                }
            }
        }
    }
}
