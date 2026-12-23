package com.example.ui.finance

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.model.CategoryKind
import com.example.core.model.TransactionType
import com.example.core.util.formatRupiah
import com.example.core.util.toIsoDate
import com.example.core.util.todayIsoDate
import com.example.data.local.entity.SavingGoalEntity
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.LedgerCard
import com.example.ui.components.SectionHeader
import com.example.ui.state.MainUiState
import com.example.ui.theme.LocalSemanticColors
import com.example.ui.theme.MoneySmallStyle

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GoalsBudgetsScreen(
    state: MainUiState,
    snackbarHostState: SnackbarHostState,
    onSaveGoal: (SavingGoalEntity) -> Unit,
    onDeleteGoal: (Long) -> Unit,
    onSaveBudget: (categoryId: Long, monthKey: String, limitAmount: Long) -> Unit,
    onDeleteBudget: (Long) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val semantic = LocalSemanticColors.current
    val privacy = state.prefs.isPrivacyEnabled
    val cycle = remember(state.prefs.paydayCycleStartDay) {
        com.example.core.util.BillingCycleHelper.currentCycle(todayIsoDate(), state.prefs.paydayCycleStartDay)
    }
    val monthKey = cycle.monthKey
    val expenseCategories = remember(state.finance.categories) {
        state.finance.categories.filter { it.kind == CategoryKind.PENGELUARAN }
    }
    val categoryMap = remember(state.finance.categories) {
        state.finance.categories.associateBy { it.id }
    }
    val monthExpenseByCat = remember(state.finance.transactions, cycle) {
        state.finance.transactions
            .filter { it.type == TransactionType.PENGELUARAN && cycle.contains(toIsoDate(it.occurredAt)) }
            .groupBy { it.categoryId ?: -1L }
            .mapValues { (_, list) -> list.sumOf { it.amount } }
    }
    val monthBudgets = remember(state.finance.categoryBudgets, monthKey) {
        state.finance.categoryBudgets.filter { it.monthKey == monthKey }
    }

    var editingGoal by remember { mutableStateOf<SavingGoalEntity?>(null) }
    var showGoalDialog by remember { mutableStateOf(false) }
    var showBudgetDialog by remember { mutableStateOf(false) }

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
                        IconButton(onClick = onBack, modifier = Modifier.testTag("goals_back_button")) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Kembali")
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Tabungan & Anggaran", style = MaterialTheme.typography.headlineSmall)
                            Text(
                                "Pantau target tabungan & batas pengeluaran bulan $monthKey",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Saving Goals
                item {
                    SectionHeader(
                        title = "Target Tabungan (${state.finance.savingGoals.size})",
                        actionLabel = "+ Tambah Target",
                        onActionClick = {
                            editingGoal = null
                            showGoalDialog = true
                        }
                    )
                }
                if (state.finance.savingGoals.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Outlined.Savings,
                            title = "Belum ada target tabungan",
                            subtitle = "Buat target seperti Dana Darurat, Gadget, atau Modal Usaha."
                        )
                    }
                } else {
                    items(state.finance.savingGoals, key = { "goal_${it.id}" }) { goal ->
                        val progress = if (goal.targetAmount > 0L) {
                            (goal.currentAmount.toFloat() / goal.targetAmount.toFloat()).coerceIn(0f, 1f)
                        } else 0f
                        LedgerCard(contentPadding = PaddingValues(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(goal.name, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = if (goal.note.isNotBlank()) goal.note else "Tercapai ${(progress * 100).toInt()}%",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row {
                                    IconButton(onClick = {
                                        editingGoal = goal
                                        showGoalDialog = true
                                    }) {
                                        Icon(Icons.Outlined.Edit, contentDescription = "Edit target", modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = { onDeleteGoal(goal.id) }) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Hapus target", modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(CircleShape),
                                color = if (progress >= 1f) semantic.income else MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                            )
                            Spacer(Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Terkumpul ${formatRupiah(goal.currentAmount, privacy)}",
                                    style = MoneySmallStyle,
                                    color = semantic.income
                                )
                                Text(
                                    text = "Target ${formatRupiah(goal.targetAmount, privacy)}",
                                    style = MoneySmallStyle,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Category Budgets
                item {
                    SectionHeader(
                        title = "Batas Anggaran Kategori (${monthBudgets.size})",
                        actionLabel = "+ Atur Batas",
                        onActionClick = { showBudgetDialog = true }
                    )
                }
                if (monthBudgets.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Outlined.PieChart,
                            title = "Belum ada batas anggaran bulan ini",
                            subtitle = "Tetapkan limit per kategori pengeluaran agar pengeluaran terkontrol."
                        )
                    }
                } else {
                    items(monthBudgets, key = { "bud_${it.id}" }) { budget ->
                        val catName = categoryMap[budget.categoryId]?.name ?: "Kategori"
                        val spent = monthExpenseByCat[budget.categoryId] ?: 0L
                        val ratio = if (budget.limitAmount > 0L) spent.toFloat() / budget.limitAmount.toFloat() else 0f
                        val isOver = spent > budget.limitAmount
                        LedgerCard(contentPadding = PaddingValues(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(catName, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = if (isOver) "Melebihi anggaran!" else "Terpakai ${(ratio * 100).toInt()}%",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isOver) semantic.expense else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { onDeleteBudget(budget.id) }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Hapus batas anggaran", modifier = Modifier.size(18.dp))
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            LinearProgressIndicator(
                                progress = { ratio.coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(CircleShape),
                                color = when {
                                    isOver -> semantic.expense
                                    ratio >= 0.8f -> semantic.business
                                    else -> semantic.income
                                },
                                trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                            )
                            Spacer(Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Terpakai ${formatRupiah(spent, privacy)}",
                                    style = MoneySmallStyle,
                                    color = if (isOver) semantic.expense else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Batas ${formatRupiah(budget.limitAmount, privacy)}",
                                    style = MoneySmallStyle,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showGoalDialog) {
        var name by remember(editingGoal?.id) { mutableStateOf(editingGoal?.name.orEmpty()) }
        var targetText by remember(editingGoal?.id) { mutableStateOf(editingGoal?.targetAmount?.toString().orEmpty()) }
        var currentText by remember(editingGoal?.id) { mutableStateOf(editingGoal?.currentAmount?.toString() ?: "0") }
        var note by remember(editingGoal?.id) { mutableStateOf(editingGoal?.note.orEmpty()) }
        val target = targetText.toLongOrNull() ?: 0L
        val current = currentText.toLongOrNull() ?: 0L

        AlertDialog(
            onDismissRequest = { showGoalDialog = false },
            title = { Text(if (editingGoal == null) "Tambah Target Tabungan" else "Edit Target Tabungan") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Nama target") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = targetText,
                        onValueChange = { targetText = it.filter(Char::isDigit) },
                        label = { Text("Nominal target (Rp)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = currentText,
                        onValueChange = { currentText = it.filter(Char::isDigit) },
                        label = { Text("Saldo terkumpul (Rp)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("Catatan (opsional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveGoal(
                            SavingGoalEntity(
                                id = editingGoal?.id ?: 0L,
                                name = name.trim(),
                                targetAmount = target,
                                currentAmount = current,
                                note = note.trim()
                            )
                        )
                        showGoalDialog = false
                    },
                    enabled = name.isNotBlank() && target > 0L
                ) { Text("Simpan") }
            },
            dismissButton = {
                TextButton(onClick = { showGoalDialog = false }) { Text("Batal") }
            }
        )
    }

    if (showBudgetDialog) {
        var selectedCatId by remember { mutableStateOf(expenseCategories.firstOrNull()?.id ?: 0L) }
        var limitText by remember { mutableStateOf("") }
        val limit = limitText.toLongOrNull() ?: 0L

        AlertDialog(
            onDismissRequest = { showBudgetDialog = false },
            title = { Text("Atur Batas Anggaran ($monthKey)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (expenseCategories.isEmpty()) {
                        Text("Tambahkan kategori pengeluaran terlebih dahulu.")
                    } else {
                        Text("Pilih Kategori", style = MaterialTheme.typography.labelMedium)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            expenseCategories.forEach { cat ->
                                FilterChip(
                                    selected = selectedCatId == cat.id,
                                    onClick = { selectedCatId = cat.id },
                                    label = { Text(cat.name) }
                                )
                            }
                        }
                        OutlinedTextField(
                            value = limitText,
                            onValueChange = { limitText = it.filter(Char::isDigit) },
                            label = { Text("Batas maksimal per bulan (Rp)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveBudget(selectedCatId, monthKey, limit)
                        showBudgetDialog = false
                    },
                    enabled = selectedCatId > 0L && limit > 0L
                ) { Text("Simpan") }
            },
            dismissButton = {
                TextButton(onClick = { showBudgetDialog = false }) { Text("Batal") }
            }
        )
    }
}
