package com.example.ui.finance

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoGraph
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.Handshake
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.model.AccountType
import com.example.core.model.AssetType
import com.example.core.model.DebtDirection
import com.example.core.model.DebtStatus
import com.example.core.model.TransactionType
import com.example.core.util.IconColorCatalog
import com.example.core.util.formatDateOnly
import com.example.core.util.formatDateTime
import com.example.core.util.formatRupiah
import com.example.core.util.formatSignedRupiah
import com.example.core.util.toIsoDate
import com.example.core.util.todayIsoDate
import com.example.data.import_pulsa.PulsaImportReport
import com.example.data.local.entity.AccountEntity
import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.DebtEntity
import com.example.data.local.entity.DebtPaymentEntity
import com.example.data.local.entity.InvestmentEntity
import com.example.data.local.entity.PulsaTransactionEntity
import com.example.data.local.entity.TransactionEntity
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.IconCircleBadge
import com.example.ui.components.LedgerCard
import com.example.ui.components.PrivacyAmountText
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.home.CompactTransactionRow
import com.example.ui.state.MainUiState
import com.example.ui.theme.LocalSemanticColors
import com.example.ui.theme.MoneyHeroStyle
import com.example.ui.theme.MoneyMediumStyle
import com.example.ui.theme.MoneySmallStyle
import kotlin.math.roundToLong

private enum class DateFilterPreset(val label: String) {
    ALL("Semua Tanggal"),
    TODAY("Hari Ini"),
    LAST_7("7 Hari"),
    THIS_MONTH("Bulan Ini"),
    CUSTOM("Pilih Tanggal")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FinanceScreen(
    state: MainUiState,
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    pulsaImportReport: PulsaImportReport?,
    showPulsaPriceReview: Boolean,
    onImportPulsaFile: (android.net.Uri) -> Unit,
    onDismissPulsaReport: () -> Unit,
    onOpenPulsaReview: () -> Unit,
    onDismissPulsaReview: () -> Unit,
    onSavePulsaPrices: (List<PulsaTransactionEntity>) -> Unit,
    onChangePulsaStatus: (Long, String, Long?) -> Unit,
    onUpdatePulsaDetail: (PulsaTransactionEntity, Long?) -> Unit,
    onEditTransaction: (TransactionEntity) -> Unit,
    onDeleteTransaction: (Long) -> Unit,
    onDeletePulsa: (Long) -> Unit,
    onUpdateDebtDetail: (DebtEntity, String, Long, Long, Long?, String, String) -> Unit,
    onRecordDebtPayment: (DebtEntity, Long, Long?, String) -> Unit,
    onAddDebtPrincipal: (DebtEntity, Long, String) -> Unit,
    onDeleteDebt: (Long) -> Unit,
    onAddInvestmentTotalModal: (String, AssetType, Double, Long, Long?, Long?) -> Unit,
    onUpdateInvestmentPrice: (InvestmentEntity, Long) -> Unit,
    onDeleteInvestment: (Long) -> Unit,
    onManageAccounts: () -> Unit,
    onManageCategories: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tabs = listOf("Pribadi", "Bisnis Pulsa", "Investasi", "Hutang/Piutang")
    val privacy = state.prefs.isPrivacyEnabled
    val accountMap = state.finance.accounts.associateBy { it.id }
    val categoryMap = state.finance.categories.associateBy { it.id }
    val pendingPulsaItems = remember(state.finance.pulsaTransactions) {
        state.finance.pulsaTransactions.filter { it.isPricePending }
    }

    val importFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onImportPulsaFile(uri)
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Keuangan",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Rekening, kategori, transfer & riwayat",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row {
                    TextButton(
                        onClick = onManageAccounts,
                        modifier = Modifier.testTag("finance_manage_accounts")
                    ) { Text("Rekening") }
                    TextButton(
                        onClick = onManageCategories,
                        modifier = Modifier.testTag("finance_manage_categories")
                    ) { Text("Kategori") }
                }
            }

            ScrollableTabRow(
                selectedTabIndex = selectedTab,
                edgePadding = 16.dp,
                containerColor = MaterialTheme.colorScheme.background,
                contentColor = MaterialTheme.colorScheme.primary
            ) {
                tabs.forEachIndexed { index, label ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { onSelectTab(index) },
                        modifier = Modifier.testTag("finance_tab_$index"),
                        text = { Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1) }
                    )
                }
            }

            when (selectedTab) {
                0 -> PersonalTabContent(
                    state = state,
                    privacy = privacy,
                    accountMap = accountMap,
                    categoryMap = categoryMap,
                    onEditTransaction = onEditTransaction,
                    onDeleteTransaction = onDeleteTransaction
                )
                1 -> PulsaTabContent(
                    items = state.finance.pulsaTransactions,
                    pendingCount = pendingPulsaItems.size,
                    accounts = state.finance.accounts,
                    businessBalance = state.finance.balances.businessBalance,
                    privacy = privacy,
                    onPickImportFile = {
                        importFileLauncher.launch(
                            arrayOf(
                                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                "application/vnd.ms-excel",
                                "text/csv",
                                "text/comma-separated-values",
                                "*/*"
                            )
                        )
                    },
                    onOpenReview = onOpenPulsaReview,
                    onChangeStatus = onChangePulsaStatus,
                    onUpdatePulsaDetail = onUpdatePulsaDetail,
                    onDeletePulsa = onDeletePulsa
                )
                2 -> InvestmentTabContent(
                    investments = state.finance.investments,
                    accounts = state.finance.accounts,
                    investAccountBalance = state.finance.balances.investmentBalance,
                    privacy = privacy,
                    onAddInvestmentTotalModal = onAddInvestmentTotalModal,
                    onUpdateInvestmentPrice = onUpdateInvestmentPrice,
                    onDeleteInvestment = onDeleteInvestment
                )
                3 -> DebtTabContent(
                    debts = state.finance.debts,
                    debtPayments = state.finance.debtPayments,
                    accounts = state.finance.accounts,
                    privacy = privacy,
                    onUpdateDebtDetail = onUpdateDebtDetail,
                    onRecordDebtPayment = onRecordDebtPayment,
                    onAddDebtPrincipal = onAddDebtPrincipal,
                    onDeleteDebt = onDeleteDebt
                )
            }
        }
    }

    if (pulsaImportReport != null) {
        PulsaImportReportDialog(
            report = pulsaImportReport,
            onDismiss = onDismissPulsaReport,
            onOpenReview = onOpenPulsaReview
        )
    }

    if (showPulsaPriceReview && pendingPulsaItems.isNotEmpty()) {
        PulsaPriceReviewSheet(
            pendingItems = pendingPulsaItems,
            onSavePrices = onSavePulsaPrices,
            onDismiss = onDismissPulsaReview
        )
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun PersonalTabContent(
    state: MainUiState,
    privacy: Boolean,
    accountMap: Map<Long, AccountEntity>,
    categoryMap: Map<Long, CategoryEntity>,
    onEditTransaction: (TransactionEntity) -> Unit,
    onDeleteTransaction: (Long) -> Unit
) {
    val semantic = LocalSemanticColors.current
    var searchQuery by remember { mutableStateOf("") }
    var showFilters by remember { mutableStateOf(false) }
    var datePreset by remember { mutableStateOf(DateFilterPreset.ALL) }
    var customDateIso by remember { mutableStateOf<String?>(null) }
    var showCustomDatePicker by remember { mutableStateOf(false) }
    var filterAccountId by remember { mutableStateOf<Long?>(null) }
    var filterCategoryId by remember { mutableStateOf<Long?>(null) }
    var filterType by remember { mutableStateOf<TransactionType?>(null) }
    var pendingDeleteTx by remember { mutableStateOf<TransactionEntity?>(null) }

    val todayIso = todayIsoDate()
    val monthPrefix = todayIso.take(7)
    val now = System.currentTimeMillis()

    val filteredTransactions = remember(
        state.finance.transactions,
        searchQuery,
        datePreset,
        customDateIso,
        filterAccountId,
        filterCategoryId,
        filterType,
        accountMap,
        categoryMap
    ) {
        val q = searchQuery.trim().lowercase()
        state.finance.transactions.filter { tx ->
            val txIso = toIsoDate(tx.occurredAt)
            val matchesDate = when (datePreset) {
                DateFilterPreset.ALL -> true
                DateFilterPreset.TODAY -> txIso == todayIso
                DateFilterPreset.LAST_7 -> tx.occurredAt >= (now - 7 * 86_400_000L)
                DateFilterPreset.THIS_MONTH -> txIso.startsWith(monthPrefix)
                DateFilterPreset.CUSTOM -> customDateIso == null || txIso == customDateIso
            }
            val matchesAccount = filterAccountId == null ||
                tx.accountId == filterAccountId ||
                tx.toAccountId == filterAccountId
            val matchesCategory = filterCategoryId == null || tx.categoryId == filterCategoryId
            val matchesType = filterType == null || tx.type == filterType
            val matchesQuery = q.isEmpty() ||
                tx.title.lowercase().contains(q) ||
                tx.note.lowercase().contains(q) ||
                tx.transferLabel.label.lowercase().contains(q) ||
                (accountMap[tx.accountId]?.name?.lowercase()?.contains(q) == true) ||
                (tx.toAccountId?.let { accountMap[it]?.name?.lowercase()?.contains(q) } == true) ||
                (tx.categoryId?.let { categoryMap[it]?.name?.lowercase()?.contains(q) } == true)

            matchesDate && matchesAccount && matchesCategory && matchesType && matchesQuery
        }
    }

    val filteredIn = filteredTransactions.filter { it.type == TransactionType.PEMASUKAN }.sumOf { it.amount }
    val filteredOut = filteredTransactions.filter { it.type == TransactionType.PENGELUARAN }.sumOf { it.amount }
    val hasActiveFilter = datePreset != DateFilterPreset.ALL ||
        filterAccountId != null ||
        filterCategoryId != null ||
        filterType != null ||
        searchQuery.isNotBlank()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            LedgerCard(containerColor = MaterialTheme.colorScheme.primaryContainer) {
                Text(
                    text = "Saldo Pribadi & Kas",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                )
                Spacer(Modifier.height(4.dp))
                PrivacyAmountText(
                    amount = state.finance.balances.personalBalance,
                    isPrivacyEnabled = privacy,
                    style = MoneyHeroStyle,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }

        item { SectionHeader(title = "Daftar Rekening") }
        items(state.finance.balances.accountBalances, key = { "acc_${it.account.id}" }) { item ->
            val accent = IconColorCatalog.resolveColor(item.account.colorHex)
            LedgerCard(
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                onClick = {
                    filterAccountId = if (filterAccountId == item.account.id) null else item.account.id
                    showFilters = true
                },
                containerColor = if (filterAccountId == item.account.id) {
                    MaterialTheme.colorScheme.secondaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerLowest
                }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconCircleBadge(
                        icon = IconColorCatalog.resolveIcon(item.account.iconName),
                        tint = accent,
                        containerColor = accent.copy(alpha = 0.14f)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(item.account.name, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                        StatusPill(
                            text = item.account.type.label,
                            textColor = when (item.account.type) {
                                AccountType.PRIBADI -> MaterialTheme.colorScheme.primary
                                AccountType.BISNIS -> semantic.business
                                AccountType.INVESTASI -> semantic.transfer
                            },
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                    PrivacyAmountText(amount = item.balance, isPrivacyEnabled = privacy, style = MoneyMediumStyle)
                }
            }
        }

        // Search & Filter Bar
        item {
            SectionHeader(
                title = "Riwayat Transaksi & Transfer",
                actionLabel = if (showFilters) "Tutup Filter" else "Filter",
                onActionClick = { showFilters = !showFilters }
            )
        }
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Cari judul, catatan, kategori, rekening...") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                trailingIcon = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Outlined.Close, contentDescription = "Bersihkan pencarian")
                            }
                        }
                        IconButton(onClick = { showFilters = !showFilters }, modifier = Modifier.testTag("tx_filter_toggle")) {
                            Icon(
                                Icons.Outlined.FilterList,
                                contentDescription = "Filter transaksi",
                                tint = if (hasActiveFilter) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                singleLine = true,
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth().testTag("tx_search_input")
            )
        }

        item {
            AnimatedVisibility(visible = showFilters) {
                LedgerCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Filter Cepat", style = MaterialTheme.typography.titleSmall)
                        if (hasActiveFilter) {
                            TextButton(onClick = {
                                searchQuery = ""
                                datePreset = DateFilterPreset.ALL
                                customDateIso = null
                                filterAccountId = null
                                filterCategoryId = null
                                filterType = null
                            }) { Text("Reset") }
                        }
                    }
                    Text("Tanggal", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        DateFilterPreset.entries.forEach { preset ->
                            FilterChip(
                                selected = datePreset == preset,
                                onClick = {
                                    datePreset = preset
                                    if (preset == DateFilterPreset.CUSTOM) showCustomDatePicker = true
                                },
                                label = {
                                    Text(
                                        if (preset == DateFilterPreset.CUSTOM && customDateIso != null) customDateIso!!
                                        else preset.label
                                    )
                                }
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("Jenis Transaksi", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = filterType == null, onClick = { filterType = null }, label = { Text("Semua") })
                        TransactionType.entries.forEach { t ->
                            FilterChip(selected = filterType == t, onClick = { filterType = if (filterType == t) null else t }, label = { Text(t.label) })
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("Rekening", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(selected = filterAccountId == null, onClick = { filterAccountId = null }, label = { Text("Semua") })
                        state.finance.accounts.forEach { acc ->
                            FilterChip(
                                selected = filterAccountId == acc.id,
                                onClick = { filterAccountId = if (filterAccountId == acc.id) null else acc.id },
                                label = { Text(acc.name) }
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("Kategori", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(selected = filterCategoryId == null, onClick = { filterCategoryId = null }, label = { Text("Semua") })
                        state.finance.categories.forEach { cat ->
                            FilterChip(
                                selected = filterCategoryId == cat.id,
                                onClick = { filterCategoryId = if (filterCategoryId == cat.id) null else cat.id },
                                label = { Text(cat.name) }
                            )
                        }
                    }
                }
            }
        }

        // Filtered summary strip
        item {
            LedgerCard(
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${filteredTransactions.size} transaksi",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "+${formatRupiah(filteredIn, privacy).removePrefix("Rp ")}",
                            style = MoneySmallStyle,
                            color = semantic.income
                        )
                        Text(
                            text = "-${formatRupiah(filteredOut, privacy).removePrefix("Rp ")}",
                            style = MoneySmallStyle,
                            color = semantic.expense
                        )
                    }
                }
            }
        }

        if (filteredTransactions.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Outlined.ReceiptLong,
                    title = if (hasActiveFilter) "Tidak ada hasil yang cocok" else "Belum ada transaksi",
                    subtitle = if (hasActiveFilter) "Coba ubah kata kunci atau reset filter." else "Gunakan tombol + untuk mencatat pemasukan, pengeluaran, atau Suntik Modal."
                )
            }
        } else {
            items(filteredTransactions, key = { "tx_${it.id}" }) { tx ->
                CompactTransactionRow(
                    tx = tx,
                    accountMap = accountMap,
                    isPrivacyEnabled = privacy,
                    categoryName = tx.categoryId?.let { categoryMap[it]?.name },
                    onEdit = { onEditTransaction(tx) },
                    onDelete = { pendingDeleteTx = tx }
                )
            }
        }
    }

    if (showCustomDatePicker) {
        val dateState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showCustomDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    dateState.selectedDateMillis?.let { customDateIso = toIsoDate(it) }
                    showCustomDatePicker = false
                }) { Text("Terapkan") }
            },
            dismissButton = {
                TextButton(onClick = { showCustomDatePicker = false }) { Text("Batal") }
            }
        ) { DatePicker(state = dateState) }
    }

    pendingDeleteTx?.let { tx ->
        AlertDialog(
            onDismissRequest = { pendingDeleteTx = null },
            title = { Text("Hapus transaksi?") },
            text = { Text("Transaksi \"${tx.title}\" akan dihapus dan saldo rekening terkait otomatis dihitung ulang.") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteTransaction(tx.id)
                        pendingDeleteTx = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Hapus") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteTx = null }) { Text("Batal") }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PulsaTabContent(
    items: List<PulsaTransactionEntity>,
    pendingCount: Int,
    accounts: List<AccountEntity>,
    businessBalance: Long,
    privacy: Boolean,
    onPickImportFile: () -> Unit,
    onOpenReview: () -> Unit,
    onChangeStatus: (Long, String, Long?) -> Unit,
    onUpdatePulsaDetail: (PulsaTransactionEntity, Long?) -> Unit,
    onDeletePulsa: (Long) -> Unit
) {
    val semantic = LocalSemanticColors.current
    var editingStatusItem by remember { mutableStateOf<PulsaTransactionEntity?>(null) }
    var editingDetailItem by remember { mutableStateOf<PulsaTransactionEntity?>(null) }

    val finalizedSuccess = items.filter {
        it.status.equals("Sukses", ignoreCase = true) && !it.isPricePending
    }
    val totalOmzet = finalizedSuccess.sumOf { it.price }
    val totalMargin = finalizedSuccess
        .filter { it.costPrice != null }
        .sumOf { it.price - (it.costPrice ?: it.price) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            LedgerCard(containerColor = semantic.businessContainer) {
                Text("Saldo Bisnis & Server Pulsa", style = MaterialTheme.typography.labelLarge, color = semantic.business)
                Spacer(Modifier.height(4.dp))
                PrivacyAmountText(amount = businessBalance, isPrivacyEnabled = privacy, style = MoneyHeroStyle, color = MaterialTheme.colorScheme.onTertiaryContainer)
                Spacer(Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Omzet Sukses", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.75f))
                        PrivacyAmountText(amount = totalOmzet, isPrivacyEnabled = privacy, style = MoneySmallStyle, color = MaterialTheme.colorScheme.onTertiaryContainer)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Estimasi Laba", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.75f))
                        PrivacyAmountText(amount = totalMargin, isPrivacyEnabled = privacy, style = MoneySmallStyle, color = semantic.income)
                    }
                }
            }
        }

        if (pendingCount > 0) {
            item {
                LedgerCard(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    onClick = onOpenReview
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "$pendingCount transaksi perlu harga jual",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                text = "Atur markup (+Rp 2.000 / +Rp 3.000) agar laba dihitung akurat.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                            )
                        }
                        FilledTonalButton(
                            onClick = onOpenReview,
                            modifier = Modifier.testTag("pulsa_review_banner_button")
                        ) { Text("Review") }
                    }
                }
            }
        }

        item {
            LedgerCard(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                Text("Impor Riwayat_Transaksi.XLSX", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(2.dp))
                Text(
                    "Otomatis membaca sheet 'Riwayat Transaksi', hanya mengimpor status SUKSES, cek duplikasi ID, dan menyimpan Harga sebagai Modal.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                FilledTonalButton(onClick = onPickImportFile, modifier = Modifier.testTag("pulsa_import_excel_button")) {
                    Icon(Icons.Outlined.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Impor File XLSX / CSV")
                }
            }
        }
        item { SectionHeader(title = "Transaksi Pulsa (${items.size})") }
        if (items.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Outlined.PhoneAndroid,
                    title = "Belum ada transaksi pulsa",
                    subtitle = "Catat manual lewat tombol + atau impor file Excel Riwayat_Transaksi.XLSX."
                )
            }
        } else {
            items(items, key = { "pulsa_${it.id}" }) { row ->
                val isSuccess = row.status.equals("Sukses", ignoreCase = true)
                val isPending = row.status.equals("Pending", ignoreCase = true)
                val (statusFg, statusBg) = when {
                    isSuccess -> semantic.income to semantic.incomeContainer
                    isPending -> semantic.business to semantic.businessContainer
                    else -> semantic.expense to semantic.expenseContainer
                }
                LedgerCard(
                    contentPadding = PaddingValues(14.dp),
                    onClick = { editingDetailItem = row }
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${row.product} (${row.nominal})", style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${row.provider} • ${row.externalId}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = buildString {
                                    if (row.phoneNumber.isNotBlank()) append("HP: ${row.phoneNumber}")
                                    if (row.customerId.isNotBlank()) {
                                        if (isNotEmpty()) append(" • ")
                                        append("ID: ${row.customerId}")
                                    }
                                }.ifBlank { row.paymentMethod },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text("${row.paymentMethod} • ${row.rawDateText.ifBlank { formatDateTime(row.transactionDate) }}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (row.costPrice != null || row.isRefunded || row.isPricePending) {
                                Spacer(Modifier.height(6.dp))
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    row.costPrice?.let { modal ->
                                        StatusPill(
                                            text = "Modal ${formatRupiah(modal, privacy)}",
                                            textColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                                        )
                                    }
                                    if (row.isPricePending) {
                                        StatusPill(
                                            text = "Perlu harga jual",
                                            textColor = semantic.business,
                                            containerColor = semantic.businessContainer
                                        )
                                    }
                                    if (row.isRefunded) {
                                        StatusPill(
                                            text = "Modal direfund",
                                            textColor = semantic.transfer,
                                            containerColor = semantic.transferContainer
                                        )
                                    }
                                }
                            }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            PrivacyAmountText(amount = row.price, isPrivacyEnabled = privacy, style = MoneyMediumStyle)
                            Spacer(Modifier.height(4.dp))
                            Surface(
                                onClick = { editingStatusItem = row },
                                shape = RoundedCornerShape(999.dp),
                                color = statusBg,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("pulsa_status_badge_${row.id}")
                            ) {
                                Text(
                                    text = "${row.status} ▾",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = statusFg,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                            Row {
                                IconButton(
                                    onClick = { editingDetailItem = row },
                                    modifier = Modifier.testTag("pulsa_edit_btn_${row.id}")
                                ) {
                                    Icon(Icons.Outlined.Edit, contentDescription = "Edit transaksi pulsa", modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { onDeletePulsa(row.id) }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Hapus transaksi pulsa", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    editingStatusItem?.let { item ->
        PulsaStatusDialog(
            item = item,
            accounts = accounts,
            onConfirm = { newStatus, refundAccId ->
                onChangeStatus(item.id, newStatus, refundAccId)
                editingStatusItem = null
            },
            onDismiss = { editingStatusItem = null }
        )
    }

    editingDetailItem?.let { item ->
        EditPulsaSheet(
            item = item,
            accounts = accounts,
            onSave = { updated, refundAccId ->
                onUpdatePulsaDetail(updated, refundAccId)
                editingDetailItem = null
            },
            onDismiss = { editingDetailItem = null }
        )
    }
}

@Composable
private fun InvestmentTabContent(
    investments: List<InvestmentEntity>,
    accounts: List<AccountEntity>,
    investAccountBalance: Long,
    privacy: Boolean,
    onAddInvestmentTotalModal: (String, AssetType, Double, Long, Long?, Long?) -> Unit,
    onUpdateInvestmentPrice: (InvestmentEntity, Long) -> Unit,
    onDeleteInvestment: (Long) -> Unit
) {
    val semantic = LocalSemanticColors.current
    var showAddDialog by remember { mutableStateOf(false) }
    var editingPriceAsset by remember { mutableStateOf<InvestmentEntity?>(null) }

    val totalMarket = investments.sumOf { (it.units * it.currentPrice).roundToLong() }
    val totalCost = investments.sumOf { (it.units * it.averageBuyPrice).roundToLong() }
    val totalGain = totalMarket - totalCost
    val totalGainPct = if (totalCost > 0L) (totalGain.toDouble() / totalCost.toDouble()) * 100.0 else 0.0

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            LedgerCard(containerColor = semantic.transferContainer) {
                Text("Nilai Portofolio Investasi", style = MaterialTheme.typography.labelLarge, color = semantic.transfer)
                Spacer(Modifier.height(4.dp))
                PrivacyAmountText(amount = totalMarket, isPrivacyEnabled = privacy, style = MoneyHeroStyle)
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        text = if (privacy) "Floating P/L: ••••" else "P/L: ${formatSignedRupiah(totalGain)} (${String.format("%.1f", totalGainPct)}%)",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (totalGain >= 0L) semantic.income else semantic.expense
                    )
                    Text("Kas: ${formatRupiah(investAccountBalance, privacy)}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item {
            SectionHeader(
                title = "Daftar Aset (${investments.size})",
                actionLabel = "+ Tambah Aset",
                onActionClick = { showAddDialog = true }
            )
        }
        if (investments.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Outlined.AutoGraph,
                    title = "Belum ada aset investasi",
                    subtitle = "Mulai tambahkan reksadana, saham, emas, atau deposito milikmu."
                )
            }
            item {
                Button(
                    onClick = { showAddDialog = true },
                    modifier = Modifier.fillMaxWidth().testTag("inv_empty_add_button")
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Tambah Aset Pertama")
                }
            }
        } else {
            items(investments, key = { "inv_${it.id}" }) { asset ->
                val modalTotal = (asset.units * asset.averageBuyPrice).roundToLong()
                val value = (asset.units * asset.currentPrice).roundToLong()
                val diff = value - modalTotal
                val diffPct = if (modalTotal > 0L) (diff.toDouble() / modalTotal.toDouble()) * 100.0 else 0.0
                LedgerCard(contentPadding = PaddingValues(14.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(asset.assetName, style = MaterialTheme.typography.titleSmall)
                            Spacer(Modifier.height(4.dp))
                            StatusPill(text = "${asset.assetType.label} • ${asset.units} unit", textColor = semantic.transfer, containerColor = semantic.transferContainer)
                        }
                        IconButton(onClick = { onDeleteInvestment(asset.id) }) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Hapus aset", modifier = Modifier.size(18.dp))
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text("Modal Beli", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            PrivacyAmountText(amount = modalTotal, isPrivacyEnabled = privacy, style = MoneySmallStyle)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Nilai Sekarang", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            PrivacyAmountText(amount = value, isPrivacyEnabled = privacy, style = MoneySmallStyle)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Floating P/L", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = if (privacy) "••••" else "${formatSignedRupiah(diff)} (${String.format("%.1f", diffPct)}%)",
                                style = MoneySmallStyle,
                                color = if (diff >= 0L) semantic.income else semantic.expense
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = { editingPriceAsset = asset },
                        modifier = Modifier.fillMaxWidth().testTag("inv_update_price_btn_${asset.id}")
                    ) {
                        Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Update Harga Terkini")
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddInvestmentDialog(
            accounts = accounts,
            onAdd = { name, type, units, totalModal, currentUnit, accId ->
                onAddInvestmentTotalModal(name, type, units, totalModal, currentUnit, accId)
                showAddDialog = false
            },
            onDismiss = { showAddDialog = false }
        )
    }

    editingPriceAsset?.let { asset ->
        UpdateInvestmentPriceDialog(
            asset = asset,
            onUpdate = { newUnitPrice ->
                onUpdateInvestmentPrice(asset, newUnitPrice)
                editingPriceAsset = null
            },
            onDismiss = { editingPriceAsset = null }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DebtTabContent(
    debts: List<DebtEntity>,
    debtPayments: List<DebtPaymentEntity>,
    accounts: List<AccountEntity>,
    privacy: Boolean,
    onUpdateDebtDetail: (DebtEntity, String, Long, Long, Long?, String, String) -> Unit,
    onRecordDebtPayment: (DebtEntity, Long, Long?, String) -> Unit,
    onAddDebtPrincipal: (DebtEntity, Long, String) -> Unit,
    onDeleteDebt: (Long) -> Unit
) {
    val semantic = LocalSemanticColors.current
    val paymentsByDebt = remember(debtPayments) { debtPayments.groupBy { it.debtId } }
    var paymentTarget by remember { mutableStateOf<Pair<DebtEntity, Boolean>?>(null) } // debt, isFullPayoff
    var topUpTarget by remember { mutableStateOf<DebtEntity?>(null) }
    var editingDebtItem by remember { mutableStateOf<DebtEntity?>(null) }
    var expandedHistoryIds by remember { mutableStateOf(setOf<Long>()) }

    val totalPiutang = debts.filter { it.direction == DebtDirection.PIUTANG }.sumOf { (it.principalAmount - it.paidAmount).coerceAtLeast(0L) }
    val totalHutang = debts.filter { it.direction == DebtDirection.HUTANG }.sumOf { (it.principalAmount - it.paidAmount).coerceAtLeast(0L) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                LedgerCard(containerColor = semantic.incomeContainer, modifier = Modifier.weight(1f)) {
                    Text("Sisa Piutang", style = MaterialTheme.typography.labelMedium, color = semantic.income)
                    Spacer(Modifier.height(4.dp))
                    PrivacyAmountText(amount = totalPiutang, isPrivacyEnabled = privacy, style = MoneyMediumStyle, color = MaterialTheme.colorScheme.onPrimaryContainer)
                }
                LedgerCard(containerColor = semantic.expenseContainer, modifier = Modifier.weight(1f)) {
                    Text("Sisa Hutang", style = MaterialTheme.typography.labelMedium, color = semantic.expense)
                    Spacer(Modifier.height(4.dp))
                    PrivacyAmountText(amount = totalHutang, isPrivacyEnabled = privacy, style = MoneyMediumStyle, color = MaterialTheme.colorScheme.onErrorContainer)
                }
            }
        }
        item { SectionHeader(title = "Catatan Hutang & Piutang") }
        if (debts.isEmpty()) {
            item {
                EmptyStateCard(icon = Icons.Outlined.Handshake, title = "Bersih dari hutang & piutang", subtitle = "Catat pinjaman atau tagihan tempo agar mudah dipantau.")
            }
        } else {
            items(debts, key = { "debt_${it.id}" }) { debt ->
                val remaining = (debt.principalAmount - debt.paidAmount).coerceAtLeast(0L)
                val progress = if (debt.principalAmount == 0L) 1f else debt.paidAmount.toFloat() / debt.principalAmount.toFloat()
                val isPiutang = debt.direction == DebtDirection.PIUTANG
                val history = paymentsByDebt[debt.id].orEmpty()
                val isExpanded = debt.id in expandedHistoryIds

                LedgerCard(contentPadding = PaddingValues(14.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(debt.personName, style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = buildString {
                                    append(debt.direction.label)
                                    append(" • Pinjam ${formatDateOnly(debt.createdAt)}")
                                    debt.dueDate?.let { append(" • Tempo ${formatDateOnly(it)}") }
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (isPiutang && debt.phoneNumber.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = semantic.transferContainer
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            Icons.Outlined.Phone,
                                            contentDescription = null,
                                            tint = semantic.transfer,
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Text(
                                            text = debt.phoneNumber,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = semantic.transfer
                                        )
                                    }
                                }
                            }
                        }
                        StatusPill(
                            text = debt.status.label,
                            textColor = if (debt.status == DebtStatus.LUNAS) semantic.income else if (isPiutang) semantic.transfer else semantic.expense,
                            containerColor = if (debt.status == DebtStatus.LUNAS) semantic.incomeContainer else if (isPiutang) semantic.transferContainer else semantic.expenseContainer
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { progress.coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                        color = if (isPiutang) semantic.income else semantic.expense,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Sisa: ${formatRupiah(remaining, privacy)}", style = MaterialTheme.typography.labelLarge)
                            Text(
                                "Pokok ${formatRupiah(debt.principalAmount, privacy)} • Terbayar ${formatRupiah(debt.paidAmount, privacy)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row {
                            IconButton(
                                onClick = { editingDebtItem = debt },
                                modifier = Modifier.testTag("debt_edit_btn_${debt.id}")
                            ) {
                                Icon(Icons.Outlined.Edit, contentDescription = "Edit detail catatan", modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { onDeleteDebt(debt.id) }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Hapus catatan", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (remaining > 0L) {
                            FilledTonalButton(
                                onClick = { paymentTarget = debt to false },
                                modifier = Modifier.testTag("debt_cicil_btn_${debt.id}")
                            ) { Text("Cicil / Bayar") }
                        }
                        OutlinedButton(
                            onClick = { topUpTarget = debt },
                            modifier = Modifier.testTag("debt_topup_btn_${debt.id}")
                        ) { Text("Tambah Nominal") }
                        if (remaining > 0L) {
                            TextButton(
                                onClick = { paymentTarget = debt to true },
                                modifier = Modifier.testTag("debt_lunasi_btn_${debt.id}")
                            ) { Text("Lunasi") }
                        }
                    }
                    if (history.isNotEmpty()) {
                        TextButton(
                            onClick = {
                                expandedHistoryIds = if (isExpanded) expandedHistoryIds - debt.id else expandedHistoryIds + debt.id
                            },
                            modifier = Modifier.padding(top = 4.dp)
                        ) {
                            Text("Riwayat Cicilan / Penambahan (${history.size})")
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                imageVector = if (isExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        AnimatedVisibility(visible = isExpanded) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                                history.forEach { entry ->
                                    val isTopUp = entry.entryType == "TOP_UP"
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = if (isTopUp) "Tambah Nominal" else "Pembayaran / Cicilan",
                                                style = MaterialTheme.typography.labelMedium
                                            )
                                            Text(
                                                text = buildString {
                                                    append(formatDateTime(entry.createdAt))
                                                    if (entry.note.isNotBlank()) append(" • ${entry.note}")
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Text(
                                            text = (if (isTopUp) "+" else "-") + formatRupiah(entry.amount, privacy),
                                            style = MoneySmallStyle,
                                            color = if (isTopUp) semantic.business else semantic.income
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    paymentTarget?.let { (debt, isFull) ->
        DebtPaymentDialog(
            debt = debt,
            accounts = accounts,
            isFullPayoff = isFull,
            onConfirm = { amount, accId, note ->
                onRecordDebtPayment(debt, amount, accId, note)
                paymentTarget = null
            },
            onDismiss = { paymentTarget = null }
        )
    }

    topUpTarget?.let { debt ->
        DebtTopUpDialog(
            debt = debt,
            onConfirm = { extra, note ->
                onAddDebtPrincipal(debt, extra, note)
                topUpTarget = null
            },
            onDismiss = { topUpTarget = null }
        )
    }

    editingDebtItem?.let { debt ->
        EditDebtDialog(
            debt = debt,
            onSave = { personName, principal, createdAt, dueDate, note, phone ->
                onUpdateDebtDetail(debt, personName, principal, createdAt, dueDate, note, phone)
                editingDebtItem = null
            },
            onDismiss = { editingDebtItem = null }
        )
    }
}
