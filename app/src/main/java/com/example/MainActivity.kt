package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.model.ThemeMode
import com.example.ui.activity.ActivityScreen
import com.example.ui.components.QuickAddMode
import com.example.ui.components.QuickAddSheet
import com.example.ui.finance.FinanceScreen
import com.example.ui.home.HomeScreen
import com.example.ui.journal.JournalScreen
import com.example.ui.lock.AppLockGateScreen
import com.example.ui.settings.ManageAccountsScreen
import com.example.ui.settings.ManageCategoriesScreen
import com.example.ui.settings.SettingsScreen
import com.example.ui.state.LifeLedgerViewModel
import com.example.ui.theme.LifeLedgerTheme

private enum class MainTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME("home", "Home", Icons.Filled.Home, Icons.Outlined.Home),
    FINANCE("finance", "Keuangan", Icons.Filled.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet),
    ACTIVITY("activity", "Aktivitas", Icons.Filled.CalendarMonth, Icons.Outlined.CalendarMonth),
    JOURNAL("journal", "Jurnal", Icons.Filled.Book, Icons.Outlined.Book)
}

private enum class OverlayRoute {
    NONE,
    SETTINGS,
    MANAGE_ACCOUNTS,
    MANAGE_CATEGORIES
}

class MainActivity : ComponentActivity() {
    private val pendingQuickAddExtra = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        pendingQuickAddExtra.value = intent?.getStringExtra(EXTRA_QUICK_ADD_MODE)
        val container = (application as LifeLedgerApp).container

        setContent {
            val vm: LifeLedgerViewModel = viewModel(factory = LifeLedgerViewModel.factory(container))
            val state by vm.uiState.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val isDark = when (state.prefs.themeMode) {
                ThemeMode.SYSTEM -> systemDark
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
            }

            LifeLedgerTheme(darkTheme = isDark) {
                val requiresLock = state.isLoaded &&
                    state.prefs.isAppLockEnabled &&
                    state.prefs.pinHash.isNotBlank()
                var isUnlocked by rememberSaveable { mutableStateOf(false) }

                if (requiresLock && !isUnlocked) {
                    AppLockGateScreen(
                        pinHash = state.prefs.pinHash,
                        pinSalt = state.prefs.pinSalt,
                        biometricEnabled = state.prefs.isBiometricEnabled,
                        onUnlocked = { isUnlocked = true }
                    )
                } else {
                    LifeLedgerRootScaffold(
                        vm = vm,
                        isDarkActive = isDark,
                        pendingQuickAddExtra = pendingQuickAddExtra.value,
                        onConsumeQuickAddExtra = { pendingQuickAddExtra.value = null }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.getStringExtra(EXTRA_QUICK_ADD_MODE)?.let {
            pendingQuickAddExtra.value = it
        }
    }

    companion object {
        const val EXTRA_QUICK_ADD_MODE = "com.example.lifeledger.EXTRA_QUICK_ADD_MODE"
    }
}

@Composable
private fun LifeLedgerRootScaffold(
    vm: LifeLedgerViewModel,
    isDarkActive: Boolean,
    pendingQuickAddExtra: String?,
    onConsumeQuickAddExtra: () -> Unit
) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    val pulsaImportReport by vm.pulsaImportReport.collectAsStateWithLifecycle()
    val showPulsaPriceReview by vm.showPulsaPriceReview.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var currentTab by rememberSaveable { mutableStateOf(MainTab.HOME) }
    var financeSubTab by rememberSaveable { mutableIntStateOf(0) }
    var activitySubTab by rememberSaveable { mutableIntStateOf(0) }
    var overlay by rememberSaveable { mutableStateOf(OverlayRoute.NONE) }
    var quickAddMode by remember { mutableStateOf<QuickAddMode?>(null) }
    var editingTransaction by remember { mutableStateOf<com.example.data.local.entity.TransactionEntity?>(null) }

    LaunchedEffect(pendingQuickAddExtra) {
        when (pendingQuickAddExtra) {
            "TRANSACTION" -> {
                overlay = OverlayRoute.NONE
                currentTab = MainTab.FINANCE
                financeSubTab = 0
                quickAddMode = QuickAddMode.TRANSACTION
                onConsumeQuickAddExtra()
            }
            "PULSA" -> {
                overlay = OverlayRoute.NONE
                currentTab = MainTab.FINANCE
                financeSubTab = 1
                quickAddMode = QuickAddMode.PULSA
                onConsumeQuickAddExtra()
            }
        }
    }

    LaunchedEffect(Unit) {
        vm.toastMessage.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    // Secondary overlay screens (Settings & Custom Managers)
    when (overlay) {
        OverlayRoute.SETTINGS -> {
            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets.safeDrawing
            ) { innerPadding ->
                SettingsScreen(
                    state = state,
                    vm = vm,
                    onBack = { overlay = OverlayRoute.NONE },
                    onOpenManageAccounts = { overlay = OverlayRoute.MANAGE_ACCOUNTS },
                    onOpenManageCategories = { overlay = OverlayRoute.MANAGE_CATEGORIES },
                    modifier = Modifier.padding(innerPadding)
                )
            }
            return
        }
        OverlayRoute.MANAGE_ACCOUNTS -> {
            ManageAccountsScreen(
                state = state,
                vm = vm,
                onBack = { overlay = OverlayRoute.NONE }
            )
            return
        }
        OverlayRoute.MANAGE_CATEGORIES -> {
            ManageCategoriesScreen(
                state = state,
                vm = vm,
                onBack = { overlay = OverlayRoute.NONE }
            )
            return
        }
        OverlayRoute.NONE -> Unit
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            floatingActionButton = {
                FloatingActionButton(
                    onClick = { quickAddMode = QuickAddMode.MENU },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("quick_add_fab")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = "Tambah cepat transaksi atau aktivitas"
                    )
                }
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                    ) {
                        MainTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                modifier = Modifier.testTag("nav_${tab.route}"),
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                )
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                    ) {
                        Spacer(Modifier.weight(1f))
                        MainTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) }
                            )
                        }
                        Spacer(Modifier.weight(1f))
                    }
                }

                Crossfade(targetState = currentTab, label = "main_tab") { tab ->
                    when (tab) {
                        MainTab.HOME -> HomeScreen(
                            state = state,
                            isDarkActive = isDarkActive,
                            onTogglePrivacy = { vm.togglePrivacyMode() },
                            onToggleTheme = {
                                vm.setThemeMode(if (isDarkActive) ThemeMode.LIGHT else ThemeMode.DARK)
                            },
                            onOpenSettings = { overlay = OverlayRoute.SETTINGS },
                            onNavigateFinance = { sub ->
                                financeSubTab = sub
                                currentTab = MainTab.FINANCE
                            },
                            onNavigateActivity = { sub ->
                                activitySubTab = sub
                                currentTab = MainTab.ACTIVITY
                            },
                            onToggleSchedule = { id, done -> vm.toggleScheduleCompleted(id, done) },
                            onQuickMoodLog = { quickAddMode = QuickAddMode.MOOD },
                            onEditTransaction = { tx -> editingTransaction = tx }
                        )
                        MainTab.FINANCE -> FinanceScreen(
                            state = state,
                            selectedTab = financeSubTab,
                            onSelectTab = { financeSubTab = it },
                            pulsaImportReport = pulsaImportReport,
                            showPulsaPriceReview = showPulsaPriceReview,
                            onImportPulsaFile = { uri -> vm.importPulsaExcel(uri) },
                            onDismissPulsaReport = { vm.dismissPulsaImportReport() },
                            onOpenPulsaReview = { vm.openPulsaPriceReview() },
                            onDismissPulsaReview = { vm.dismissPulsaPriceReview() },
                            onSavePulsaPrices = { updates -> vm.applyPulsaSellPrices(updates) },
                            onChangePulsaStatus = { id, status, accId -> vm.changePulsaStatus(id, status, accId) },
                            onUpdatePulsaDetail = { updated, refundAccId -> vm.updatePulsaDetail(updated, refundAccId) },
                            onEditTransaction = { tx -> editingTransaction = tx },
                            onDeleteTransaction = { vm.deleteTransaction(it) },
                            onDeletePulsa = { vm.deletePulsa(it) },
                            onUpdateDebtDetail = { debt, person, principal, createdAt, dueDate, note, phone ->
                                vm.updateDebtDetail(debt, person, principal, createdAt, dueDate, note, phone)
                            },
                            onRecordDebtPayment = { debt, amount, accId, note -> vm.recordDebtPayment(debt, amount, accId, note) },
                            onAddDebtPrincipal = { debt, extra, note -> vm.addDebtPrincipal(debt, extra, note) },
                            onDeleteDebt = { vm.deleteDebt(it) },
                            onAddInvestmentTotalModal = { name, type, units, totalModal, currentUnit, accId ->
                                vm.saveInvestmentTotalModal(name, type, units, totalModal, currentUnit, accId)
                            },
                            onUpdateInvestmentPrice = { asset, newUnitPrice -> vm.updateInvestmentPrice(asset, newUnitPrice) },
                            onDeleteInvestment = { vm.deleteInvestment(it) },
                            onManageAccounts = { overlay = OverlayRoute.MANAGE_ACCOUNTS },
                            onManageCategories = { overlay = OverlayRoute.MANAGE_CATEGORIES }
                        )
                        MainTab.ACTIVITY -> ActivityScreen(
                            state = state,
                            selectedTab = activitySubTab,
                            onSelectTab = { activitySubTab = it },
                            onAddMoodQuick = { level -> vm.addMood(level, "", "") },
                            onDeleteMood = { vm.deleteMood(it) },
                            onDeleteActivity = { vm.deleteActivity(it) },
                            onToggleSchedule = { id, done -> vm.toggleScheduleCompleted(id, done) },
                            onDeleteSchedule = { vm.deleteSchedule(it) },
                            onToggleHabitForDate = { id, date -> vm.toggleHabitForDate(id, date) },
                            onIncrementHabitProgress = { id, date -> vm.incrementHabitProgress(id, date) },
                            onUpdateHabitTarget = { id, name, desc, period, count ->
                                vm.updateHabitTarget(id, name, desc, period, count)
                            },
                            onToggleFreezeForDate = { id, date -> vm.toggleFreezeForDate(id, date) },
                            onAddFreezeToken = { id -> vm.addFreezeToken(id) },
                            onSaveHabitAlarm = { habit, timeHm, enabled, daysCsv, sound, vibrate ->
                                vm.saveHabitAlarm(habit, timeHm, enabled, daysCsv, sound, vibrate)
                            },
                            onDeleteHabit = { vm.deleteHabit(it) }
                        )
                        MainTab.JOURNAL -> JournalScreen(
                            state = state,
                            onSaveJournal = { id, date, title, content, gratitude, mood, tags ->
                                vm.saveJournal(id, date, title, content, gratitude, mood, tags)
                            },
                            onDeleteJournal = { vm.deleteJournal(it) }
                        )
                    }
                }
            }
        }
    }

    if (quickAddMode != null || editingTransaction != null) {
        QuickAddSheet(
            state = state,
            initialMode = quickAddMode ?: QuickAddMode.TRANSACTION,
            editingTransaction = editingTransaction,
            vm = vm,
            onDismiss = {
                quickAddMode = null
                editingTransaction = null
            }
        )
    }
}
