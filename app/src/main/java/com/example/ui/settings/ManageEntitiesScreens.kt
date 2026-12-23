package com.example.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Balance
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.model.AccountType
import com.example.core.model.CategoryKind
import com.example.core.util.IconColorCatalog
import com.example.core.util.formatRupiah
import com.example.core.util.formatSignedRupiah
import com.example.data.local.entity.AccountEntity
import com.example.data.local.entity.CategoryEntity
import com.example.ui.components.IconCircleBadge
import com.example.ui.components.LedgerCard
import com.example.ui.components.PrivacyAmountText
import com.example.ui.components.StatusPill
import com.example.ui.state.LifeLedgerViewModel
import com.example.ui.state.MainUiState
import com.example.ui.theme.LocalSemanticColors
import com.example.ui.theme.MoneyMediumStyle

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ManageAccountsScreen(
    state: MainUiState,
    vm: LifeLedgerViewModel,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    var editing by remember { mutableStateOf<AccountEntity?>(null) }
    var showDialog by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<AccountEntity?>(null) }
    var reconcileTarget by remember { mutableStateOf<Pair<AccountEntity, Long>?>(null) }
    var filterTab by remember { mutableIntStateOf(0) }
    val balanceMap = state.finance.balances.accountBalances.associate { it.account.id to it.balance }

    val pulsaOn = state.prefs.modulePulsaEnabled
    val investOn = state.prefs.moduleInvestmentsEnabled
    val allowedAccountTypes = remember(pulsaOn, investOn) {
        buildList {
            add(AccountType.PRIBADI)
            if (pulsaOn) add(AccountType.BISNIS)
            if (investOn) add(AccountType.INVESTASI)
        }
    }
    val filterTabs = remember(pulsaOn, investOn) {
        buildList {
            add(null to "Semua")
            add(AccountType.PRIBADI to "Pribadi")
            if (pulsaOn) add(AccountType.BISNIS to "Bisnis")
            if (investOn) add(AccountType.INVESTASI to "Investasi")
        }
    }
    val safeFilterTab = filterTab.coerceIn(0, filterTabs.lastIndex)
    val activeTypeFilter = filterTabs[safeFilterTab].first
    val filteredAccounts = if (activeTypeFilter == null) {
        state.finance.accounts
    } else {
        state.finance.accounts.filter { it.type == activeTypeFilter }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { editing = null; showDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("manage_accounts_add_fab")
            ) { Icon(Icons.Outlined.Add, contentDescription = "Tambah rekening") }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(modifier = Modifier.fillMaxSize().widthIn(max = 680.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Kembali")
                    }
                    Column {
                        Text("Kelola Rekening / Dompet", style = MaterialTheme.typography.headlineSmall)
                        Text("${state.finance.accounts.size} rekening aktif", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                ScrollableTabRow(selectedTabIndex = safeFilterTab, edgePadding = 16.dp) {
                    filterTabs.forEachIndexed { idx, (_, lbl) ->
                        Tab(selected = safeFilterTab == idx, onClick = { filterTab = idx }, text = { Text(lbl) })
                    }
                }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filteredAccounts, key = { it.id }) { acc ->
                        val accent = IconColorCatalog.resolveColor(acc.colorHex)
                        val activeBalance = balanceMap[acc.id] ?: acc.initialBalance
                        LedgerCard(contentPadding = PaddingValues(12.dp), onClick = { editing = acc; showDialog = true }) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconCircleBadge(
                                    icon = IconColorCatalog.resolveIcon(acc.iconName),
                                    tint = accent,
                                    containerColor = accent.copy(alpha = 0.14f)
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(acc.name, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = "Saldo awal: ${formatRupiah(acc.initialBalance, state.prefs.isPrivacyEnabled)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                                        StatusPill(
                                            text = acc.type.label,
                                            textColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                            containerColor = MaterialTheme.colorScheme.secondaryContainer
                                        )
                                        PrivacyAmountText(amount = activeBalance, isPrivacyEnabled = state.prefs.isPrivacyEnabled, style = MoneyMediumStyle)
                                    }
                                }
                                IconButton(onClick = { editing = acc; showDialog = true }) {
                                    Icon(Icons.Outlined.Edit, contentDescription = "Edit rekening")
                                }
                                if (state.finance.accounts.size > 1) {
                                    IconButton(onClick = { pendingDelete = acc }) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Hapus rekening", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = { reconcileTarget = acc to activeBalance },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("reconcile_account_btn_${acc.id}")
                            ) {
                                Icon(Icons.Outlined.Balance, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Cek / Sesuaikan Saldo")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDialog) {
        var name by remember(editing) { mutableStateOf(editing?.name.orEmpty()) }
        var type by remember(editing, allowedAccountTypes) {
            val existing = editing?.type
            mutableStateOf(
                if (existing != null && existing in allowedAccountTypes) existing
                else AccountType.PRIBADI
            )
        }
        var balanceText by remember(editing) { mutableStateOf((editing?.initialBalance ?: 0L).toString()) }
        var iconKey by remember(editing) { mutableStateOf(editing?.iconName ?: "wallet") }
        var colorHex by remember(editing) { mutableStateOf(editing?.colorHex ?: "#3D6B57") }

        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text(if (editing == null) "Tambah Rekening" else "Edit Rekening") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nama rekening / dompet") }, singleLine = true)
                    OutlinedTextField(
                        value = balanceText,
                        onValueChange = { balanceText = it.filter { ch -> ch.isDigit() || ch == '-' } },
                        label = { Text("Saldo awal (Rp)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                    Text("Jenis Rekening", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        allowedAccountTypes.forEach { t ->
                            FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t.label) })
                        }
                    }
                    ColorPickerRow(selectedHex = colorHex, onSelect = { colorHex = it })
                    IconPickerRow(selectedKey = iconKey, onSelect = { iconKey = it })
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        vm.saveAccount(
                            id = editing?.id ?: 0L,
                            name = name,
                            type = type,
                            initialBalance = balanceText.toLongOrNull() ?: 0L,
                            iconName = iconKey,
                            colorHex = colorHex
                        )
                        showDialog = false
                    },
                    enabled = name.isNotBlank()
                ) { Text("Simpan") }
            },
            dismissButton = { TextButton(onClick = { showDialog = false }) { Text("Batal") } }
        )
    }

    pendingDelete?.let { acc ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Hapus rekening \"${acc.name}\"?") },
            text = { Text("Rekening akan diarsipkan agar riwayat transaksi lama tetap aman dan tidak rusak.") },
            confirmButton = {
                Button(
                    onClick = {
                        vm.archiveAccount(acc.id)
                        pendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Hapus") }
            },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text("Batal") } }
        )
    }

    reconcileTarget?.let { (acc, currentBal) ->
        val semantic = LocalSemanticColors.current
        var actualInput by remember(acc) { mutableStateOf(currentBal.toString()) }
        val actualBal = actualInput.filter { it.isDigit() || it == '-' }.toLongOrNull()
        val diff = actualBal?.minus(currentBal)

        AlertDialog(
            onDismissRequest = { reconcileTarget = null },
            title = { Text("Sesuaikan Saldo • ${acc.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Saldo di aplikasi: ${formatRupiah(currentBal)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = actualInput,
                        onValueChange = { actualInput = it.filter { ch -> ch.isDigit() || ch == '-' } },
                        label = { Text("Saldo asli saat ini (Rp)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("reconcile_actual_input")
                    )
                    if (diff != null) {
                        val infoText = when {
                            diff == 0L -> "Saldo sudah cocok! Tidak perlu transaksi penyesuaian."
                            diff > 0L -> "Selisih: ${formatSignedRupiah(diff)} → Dicatat sebagai Pemasukan \"Penyesuaian Saldo\""
                            else -> "Selisih: ${formatSignedRupiah(diff)} → Dicatat sebagai Pengeluaran \"Penyesuaian Saldo\""
                        }
                        Text(
                            text = infoText,
                            style = MaterialTheme.typography.bodySmall,
                            color = when {
                                diff == 0L -> MaterialTheme.colorScheme.onSurfaceVariant
                                diff > 0L -> semantic.income
                                else -> semantic.expense
                            }
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (actualBal != null) {
                            vm.reconcileAccountBalance(acc, currentBal, actualBal)
                        }
                        reconcileTarget = null
                    },
                    enabled = actualBal != null && diff != 0L,
                    modifier = Modifier.testTag("reconcile_confirm_btn")
                ) { Text("Sesuaikan") }
            },
            dismissButton = {
                TextButton(onClick = { reconcileTarget = null }) { Text("Batal") }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ManageCategoriesScreen(
    state: MainUiState,
    vm: LifeLedgerViewModel,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    var editing by remember { mutableStateOf<CategoryEntity?>(null) }
    var showDialog by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<CategoryEntity?>(null) }
    var filterTab by remember { mutableIntStateOf(0) }

    val filteredCategories = when (filterTab) {
        1 -> state.finance.categories.filter { it.kind == CategoryKind.PEMASUKAN }
        2 -> state.finance.categories.filter { it.kind == CategoryKind.PENGELUARAN }
        3 -> state.finance.categories.filter { it.kind == CategoryKind.INVESTASI }
        else -> state.finance.categories
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { editing = null; showDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("manage_categories_add_fab")
            ) { Icon(Icons.Outlined.Add, contentDescription = "Tambah kategori") }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(modifier = Modifier.fillMaxSize().widthIn(max = 680.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Kembali")
                    }
                    Column {
                        Text("Kelola Kategori Custom", style = MaterialTheme.typography.headlineSmall)
                        Text("${state.finance.categories.size} kategori aktif", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                ScrollableTabRow(selectedTabIndex = filterTab, edgePadding = 16.dp) {
                    listOf("Semua", "Pemasukan", "Pengeluaran", "Investasi").forEachIndexed { idx, lbl ->
                        Tab(selected = filterTab == idx, onClick = { filterTab = idx }, text = { Text(lbl) })
                    }
                }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filteredCategories, key = { it.id }) { cat ->
                        val accent = IconColorCatalog.resolveColor(cat.colorHex)
                        LedgerCard(contentPadding = PaddingValues(12.dp), onClick = { editing = cat; showDialog = true }) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconCircleBadge(
                                    icon = IconColorCatalog.resolveIcon(cat.iconName),
                                    tint = accent,
                                    containerColor = accent.copy(alpha = 0.14f)
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(cat.name, style = MaterialTheme.typography.titleSmall)
                                    StatusPill(
                                        text = cat.kind.label,
                                        textColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                        modifier = Modifier.padding(top = 4.dp)
                                    )
                                }
                                IconButton(onClick = { editing = cat; showDialog = true }) {
                                    Icon(Icons.Outlined.Edit, contentDescription = "Edit kategori")
                                }
                                IconButton(onClick = { pendingDelete = cat }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Hapus kategori", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDialog) {
        var name by remember(editing) { mutableStateOf(editing?.name.orEmpty()) }
        var kind by remember(editing) {
            mutableStateOf(
                editing?.kind ?: when (filterTab) {
                    1 -> CategoryKind.PEMASUKAN
                    3 -> CategoryKind.INVESTASI
                    else -> CategoryKind.PENGELUARAN
                }
            )
        }
        var iconKey by remember(editing) { mutableStateOf(editing?.iconName ?: "category") }
        var colorHex by remember(editing) { mutableStateOf(editing?.colorHex ?: "#557A67") }
        var userPickedIcon by remember(editing) { mutableStateOf(editing != null) }
        var userPickedColor by remember(editing) { mutableStateOf(editing != null) }
        val suggestion = remember(name) { IconColorCatalog.suggestForCategoryName(name) }

        val effectiveIconKey = if (!userPickedIcon && suggestion.icons.isNotEmpty()) {
            suggestion.icons.first().key
        } else iconKey
        val effectiveColorHex = if (!userPickedColor && suggestion.colorHex != null) {
            suggestion.colorHex
        } else colorHex

        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text(if (editing == null) "Tambah Kategori" else "Edit Kategori") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Nama kategori") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("category_name_input")
                    )
                    Text("Jenis Kategori", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        CategoryKind.entries.forEach { k ->
                            FilterChip(selected = kind == k, onClick = { kind = k }, label = { Text(k.label) })
                        }
                    }
                    if (suggestion.icons.isNotEmpty() || suggestion.colorHex != null) {
                        CategorySuggestionRow(
                            suggestedIcons = suggestion.icons,
                            suggestedColorHex = suggestion.colorHex,
                            selectedIconKey = effectiveIconKey,
                            selectedColorHex = effectiveColorHex,
                            onPickIcon = {
                                iconKey = it
                                userPickedIcon = true
                            },
                            onPickColor = {
                                colorHex = it
                                userPickedColor = true
                            }
                        )
                    }
                    ColorPickerRow(
                        selectedHex = effectiveColorHex,
                        onSelect = {
                            colorHex = it
                            userPickedColor = true
                        }
                    )
                    IconPickerRow(
                        selectedKey = effectiveIconKey,
                        onSelect = {
                            iconKey = it
                            userPickedIcon = true
                        }
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        vm.saveCategory(
                            id = editing?.id ?: 0L,
                            name = name,
                            kind = kind,
                            iconName = effectiveIconKey,
                            colorHex = effectiveColorHex
                        )
                        showDialog = false
                    },
                    enabled = name.isNotBlank()
                ) { Text("Simpan") }
            },
            dismissButton = { TextButton(onClick = { showDialog = false }) { Text("Batal") } }
        )
    }

    pendingDelete?.let { cat ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Hapus kategori \"${cat.name}\"?") },
            text = { Text("Kategori akan dihapus dari pilihan baru tanpa menghapus transaksi lama.") },
            confirmButton = {
                Button(
                    onClick = {
                        vm.archiveCategory(cat.id)
                        pendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Hapus") }
            },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text("Batal") } }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColorPickerRow(selectedHex: String, onSelect: (String) -> Unit) {
    Column {
        Text("Warna", style = MaterialTheme.typography.labelMedium)
        Spacer(Modifier.height(4.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            IconColorCatalog.colors.forEach { opt ->
                val isSelected = selectedHex.equals(opt.hex, ignoreCase = true)
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(opt.color)
                        .border(
                            width = if (isSelected) 3.dp else 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outlineVariant,
                            shape = CircleShape
                        )
                        .clickable { onSelect(opt.hex) }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategorySuggestionRow(
    suggestedIcons: List<com.example.core.util.IconOption>,
    suggestedColorHex: String?,
    selectedIconKey: String,
    selectedColorHex: String,
    onPickIcon: (String) -> Unit,
    onPickColor: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(
                imageVector = Icons.Outlined.AutoAwesome,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
            Text("Saran untukmu:", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            itemVerticalAlignment = Alignment.CenterVertically
        ) {
            suggestedIcons.forEach { opt ->
                val selected = opt.key == selectedIconKey
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(
                            if (selected) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surface
                        )
                        .border(
                            width = if (selected) 2.dp else 1.dp,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                            shape = CircleShape
                        )
                        .clickable { onPickIcon(opt.key) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = opt.icon,
                        contentDescription = "Pilih saran ${opt.label}",
                        tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            if (suggestedColorHex != null) {
                val colOpt = IconColorCatalog.colors.firstOrNull { it.hex.equals(suggestedColorHex, ignoreCase = true) }
                if (colOpt != null) {
                    val isColSelected = selectedColorHex.equals(colOpt.hex, ignoreCase = true)
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(colOpt.color)
                            .border(
                                width = if (isColSelected) 3.dp else 1.dp,
                                color = if (isColSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outlineVariant,
                                shape = CircleShape
                            )
                            .clickable { onPickColor(colOpt.hex) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IconPickerRow(selectedKey: String, onSelect: (String) -> Unit) {
    val grouped = remember { IconColorCatalog.icons.groupBy { it.group } }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Ikon (${IconColorCatalog.icons.size} pilihan)", style = MaterialTheme.typography.labelMedium)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 220.dp)
                .clip(MaterialTheme.shapes.medium)
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .verticalScroll(rememberScrollState())
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            grouped.forEach { (groupName, groupIcons) ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = groupName,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        groupIcons.forEach { opt ->
                            val selected = opt.key == selectedKey
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (selected) MaterialTheme.colorScheme.primaryContainer
                                        else MaterialTheme.colorScheme.surfaceContainerHigh
                                    )
                                    .border(
                                        width = if (selected) 2.dp else 0.dp,
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                                        shape = CircleShape
                                    )
                                    .clickable { onSelect(opt.key) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = opt.icon,
                                    contentDescription = opt.label,
                                    tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
