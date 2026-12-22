package com.example.ui.finance

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.util.formatRupiah
import com.example.core.util.todayIsoDate
import com.example.data.local.entity.RecurringBillEntity
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.LedgerCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.state.MainUiState
import com.example.ui.theme.LocalSemanticColors
import com.example.ui.theme.MoneyMediumStyle
import java.util.Calendar

fun computeBillDaysRemaining(dueDayOfMonth: Int): Int {
    val cal = Calendar.getInstance()
    val todayDay = cal.get(Calendar.DAY_OF_MONTH)
    val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    val effectiveDueDay = dueDayOfMonth.coerceIn(1, maxDay)
    return effectiveDueDay - todayDay
}

@Composable
fun RecurringBillsScreen(
    state: MainUiState,
    snackbarHostState: SnackbarHostState,
    onSaveBill: (RecurringBillEntity) -> Unit,
    onMarkPaid: (Long, String) -> Unit,
    onDeleteBill: (Long) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val semantic = LocalSemanticColors.current
    val privacy = state.prefs.isPrivacyEnabled
    val currentMonthKey = remember { todayIsoDate().take(7) }
    var editingBill by remember { mutableStateOf<RecurringBillEntity?>(null) }
    var showDialog by remember { mutableStateOf(false) }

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
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("bills_back_button")) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Kembali")
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Tagihan Rutin", style = MaterialTheme.typography.headlineSmall)
                            Text(
                                "Pengingat H-3 di Home & notifikasi lokal harian",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                item {
                    SectionHeader(
                        title = "Daftar Tagihan (${state.finance.recurringBills.size})",
                        actionLabel = "+ Tambah Tagihan",
                        onActionClick = {
                            editingBill = null
                            showDialog = true
                        }
                    )
                }

                if (state.finance.recurringBills.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Outlined.NotificationsActive,
                            title = "Belum ada tagihan rutin",
                            subtitle = "Tambahkan Wi-Fi, listrik, kontrakan, atau cicilan bulanan."
                        )
                    }
                } else {
                    items(state.finance.recurringBills, key = { "bill_${it.id}" }) { bill ->
                        val isPaidThisMonth = bill.lastPaidMonthKey == currentMonthKey
                        val daysLeft = computeBillDaysRemaining(bill.dueDayOfMonth)
                        val isDueSoon = !isPaidThisMonth && bill.isActive && daysLeft in 0..3
                        val isOverdue = !isPaidThisMonth && bill.isActive && daysLeft < 0

                        LedgerCard(contentPadding = PaddingValues(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(bill.name, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = "Jatuh tempo tgl ${bill.dueDayOfMonth}" +
                                            if (bill.note.isNotBlank()) " • ${bill.note}" else "",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    StatusPill(
                                        text = when {
                                            !bill.isActive -> "Nonaktif"
                                            isPaidThisMonth -> "Lunas Bulan Ini"
                                            isOverdue -> "Terlewat ${-daysLeft} hari"
                                            daysLeft == 0 -> "Jatuh Tempo Hari Ini"
                                            isDueSoon -> "H-$daysLeft"
                                            else -> "H-$daysLeft"
                                        },
                                        textColor = when {
                                            !bill.isActive -> MaterialTheme.colorScheme.onSurfaceVariant
                                            isPaidThisMonth -> semantic.income
                                            isOverdue || isDueSoon -> semantic.expense
                                            else -> semantic.transfer
                                        },
                                        containerColor = when {
                                            !bill.isActive -> MaterialTheme.colorScheme.surfaceContainerHigh
                                            isPaidThisMonth -> semantic.incomeContainer
                                            isOverdue || isDueSoon -> semantic.expenseContainer
                                            else -> semantic.transferContainer
                                        }
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = formatRupiah(bill.amount, privacy),
                                        style = MoneyMediumStyle
                                    )
                                    Row {
                                        IconButton(onClick = {
                                            editingBill = bill
                                            showDialog = true
                                        }) {
                                            Icon(Icons.Outlined.Edit, contentDescription = "Edit tagihan", modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(onClick = { onDeleteBill(bill.id) }) {
                                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Hapus tagihan", modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                            if (!isPaidThisMonth && bill.isActive) {
                                Spacer(Modifier.height(8.dp))
                                FilledTonalButton(
                                    onClick = { onMarkPaid(bill.id, currentMonthKey) },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Tandai Lunas ($currentMonthKey)")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDialog) {
        var name by remember(editingBill?.id) { mutableStateOf(editingBill?.name.orEmpty()) }
        var amountText by remember(editingBill?.id) { mutableStateOf(editingBill?.amount?.toString().orEmpty()) }
        var dueDayText by remember(editingBill?.id) { mutableStateOf((editingBill?.dueDayOfMonth ?: 25).toString()) }
        var note by remember(editingBill?.id) { mutableStateOf(editingBill?.note.orEmpty()) }
        var isActive by remember(editingBill?.id) { mutableStateOf(editingBill?.isActive ?: true) }
        val amount = amountText.toLongOrNull() ?: 0L
        val dueDay = (dueDayText.toIntOrNull() ?: 1).coerceIn(1, 31)

        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text(if (editingBill == null) "Tambah Tagihan Rutin" else "Edit Tagihan Rutin") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Nama tagihan") },
                        placeholder = { Text("mis. Wi-Fi Rumah") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = amountText,
                            onValueChange = { amountText = it.filter(Char::isDigit) },
                            label = { Text("Nominal (Rp)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = dueDayText,
                            onValueChange = { dueDayText = it.filter(Char::isDigit).take(2) },
                            label = { Text("Tgl (1-31)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.width(100.dp)
                        )
                    }
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("Catatan (opsional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Aktifkan pengingat", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = isActive, onCheckedChange = { isActive = it })
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveBill(
                            RecurringBillEntity(
                                id = editingBill?.id ?: 0L,
                                name = name.trim(),
                                amount = amount,
                                dueDayOfMonth = dueDay,
                                lastPaidMonthKey = editingBill?.lastPaidMonthKey.orEmpty(),
                                note = note.trim(),
                                isActive = isActive
                            )
                        )
                        showDialog = false
                    },
                    enabled = name.isNotBlank() && amount > 0L
                ) { Text("Simpan") }
            },
            dismissButton = {
                TextButton(onClick = { showDialog = false }) { Text("Batal") }
            }
        )
    }
}
