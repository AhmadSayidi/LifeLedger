package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.model.ThemeMode
import com.example.core.model.TransactionType
import com.example.ui.activity.ActivityScreen
import com.example.ui.components.QuickAddMode
import com.example.ui.components.QuickAddSheet
import com.example.ui.components.TransactionPrefill
import com.example.ui.components.VoiceInputDialog
import com.example.ui.finance.FinanceScreen
import com.example.ui.finance.GoalsBudgetsScreen
import com.example.ui.finance.MonthlyReportScreen
import com.example.ui.finance.RecurringBillsScreen
import com.example.ui.gamification.GamificationScreen
import com.example.ui.home.DailySummarySheet
import com.example.ui.home.GlobalSearchSheet
import com.example.ui.home.HomeScreen
import com.example.ui.journal.JournalScreen
import com.example.ui.lock.AppLockGateScreen
import com.example.ui.settings.ManageAccountsScreen
import com.example.ui.settings.ManageCategoriesScreen
import com.example.ui.settings.SettingsScreen
import com.example.ui.social.ChatRoomScreen
import com.example.ui.social.CreateSplitBillDialog
import com.example.ui.social.SocialScreen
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
    MANAGE_CATEGORIES,
    MONTHLY_REPORT,
    GOALS_BUDGETS,
    RECURRING_BILLS,
    GAMIFICATION,
    SOCIAL,
    CHAT_ROOM
}

class MainActivity : ComponentActivity() {
    private val pendingQuickAddExtra = mutableStateOf<String?>(null)
    private val pendingOpenDailySummary = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        pendingQuickAddExtra.value = intent?.getStringExtra(EXTRA_QUICK_ADD_MODE)
        pendingOpenDailySummary.value = intent?.getBooleanExtra(EXTRA_OPEN_DAILY_SUMMARY, false) == true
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

            LifeLedgerTheme(
                darkTheme = isDark,
                accentPalette = state.prefs.accentPalette,
                fontScale = state.prefs.fontScale
            ) {
                val requiresLock = state.isLoaded &&
                    state.prefs.isAppLockEnabled &&
                    state.prefs.pinHash.isNotBlank()
                val requiresOnboarding = state.isLoaded && !state.prefs.onboardingCompleted
                var isUnlocked by rememberSaveable { mutableStateOf(false) }

                when {
                    requiresLock && !isUnlocked -> {
                        AppLockGateScreen(
                            pinHash = state.prefs.pinHash,
                            pinSalt = state.prefs.pinSalt,
                            biometricEnabled = state.prefs.isBiometricEnabled,
                            onUnlocked = { isUnlocked = true }
                        )
                    }
                    requiresOnboarding -> {
                        Scaffold(
                            contentWindowInsets = WindowInsets.safeDrawing,
                            containerColor = MaterialTheme.colorScheme.background
                        ) { innerPadding ->
                            com.example.ui.onboarding.OnboardingScreen(
                                onComplete = { pulsaOn, investOn, loadTemplates ->
                                    vm.completeOnboarding(pulsaOn, investOn, loadTemplates)
                                },
                                modifier = Modifier.padding(innerPadding)
                            )
                        }
                    }
                    else -> {
                        LifeLedgerRootScaffold(
                            vm = vm,
                            isDarkActive = isDark,
                            pendingQuickAddExtra = pendingQuickAddExtra.value,
                            onConsumeQuickAddExtra = { pendingQuickAddExtra.value = null },
                            pendingOpenDailySummary = pendingOpenDailySummary.value,
                            onConsumeOpenDailySummary = { pendingOpenDailySummary.value = false }
                        )
                    }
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
        if (intent.getBooleanExtra(EXTRA_OPEN_DAILY_SUMMARY, false)) {
            pendingOpenDailySummary.value = true
        }
    }

    companion object {
        const val EXTRA_QUICK_ADD_MODE = "com.example.lifeledger.EXTRA_QUICK_ADD_MODE"
        const val EXTRA_OPEN_DAILY_SUMMARY = "com.example.lifeledger.EXTRA_OPEN_DAILY_SUMMARY"
    }
}

@Composable
private fun LifeLedgerRootScaffold(
    vm: LifeLedgerViewModel,
    isDarkActive: Boolean,
    pendingQuickAddExtra: String?,
    onConsumeQuickAddExtra: () -> Unit,
    pendingOpenDailySummary: Boolean,
    onConsumeOpenDailySummary: () -> Unit
) {
    val context = LocalContext.current
    val state by vm.uiState.collectAsStateWithLifecycle()
    val socialState by vm.socialState.collectAsStateWithLifecycle()
    val splitBills by vm.splitBills.collectAsStateWithLifecycle()
    val activeChatFriend by vm.activeChatFriend.collectAsStateWithLifecycle()
    val activeChatMessages by vm.activeChatMessages.collectAsStateWithLifecycle()
    val chatError by vm.chatError.collectAsStateWithLifecycle()
    val pulsaImportReport by vm.pulsaImportReport.collectAsStateWithLifecycle()
    val showPulsaPriceReview by vm.showPulsaPriceReview.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var currentTab by rememberSaveable { mutableStateOf(MainTab.HOME) }
    var financeSubTab by rememberSaveable { mutableIntStateOf(0) }
    var activitySubTab by rememberSaveable { mutableIntStateOf(0) }
    var socialInitialTab by rememberSaveable { mutableIntStateOf(0) }
    var overlay by rememberSaveable { mutableStateOf(OverlayRoute.NONE) }
    var showGlobalSearch by remember { mutableStateOf(false) }
    var showDailySummary by remember { mutableStateOf(false) }
    var showVoiceInput by remember { mutableStateOf(false) }
    var showChatSplitBillDialog by remember { mutableStateOf(false) }
    var transactionPrefill by remember { mutableStateOf<TransactionPrefill?>(null) }
    var unlockedModules by remember { mutableStateOf(setOf<String>()) }
    var quickAddMode by remember { mutableStateOf<QuickAddMode?>(null) }
    var editingTransaction by remember { mutableStateOf<com.example.data.local.entity.TransactionEntity?>(null) }

    val audioPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) showVoiceInput = true
        else vm.showInfoToast("Izin mikrofon diperlukan untuk catat via suara.")
    }

    LaunchedEffect(pendingOpenDailySummary) {
        if (pendingOpenDailySummary) {
            overlay = OverlayRoute.NONE
            currentTab = MainTab.HOME
            showDailySummary = true
            onConsumeOpenDailySummary()
        }
    }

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
                    onOpenGoalsBudgets = { overlay = OverlayRoute.GOALS_BUDGETS },
                    onOpenRecurringBills = { overlay = OverlayRoute.RECURRING_BILLS },
                    socialState = socialState,
                    onOpenSocial = { overlay = OverlayRoute.SOCIAL },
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
        OverlayRoute.MONTHLY_REPORT -> {
            MonthlyReportScreen(
                state = state,
                snackbarHostState = snackbarHostState,
                onExportCsv = { report -> vm.exportMonthlyReportCsv(report) },
                onExportPdf = { report -> vm.exportMonthlyReportPdf(report) },
                onBack = { overlay = OverlayRoute.NONE }
            )
            return
        }
        OverlayRoute.GOALS_BUDGETS -> {
            GoalsBudgetsScreen(
                state = state,
                snackbarHostState = snackbarHostState,
                onSaveGoal = { vm.saveSavingGoal(it) },
                onDeleteGoal = { vm.deleteSavingGoal(it) },
                onSaveBudget = { catId, mk, limit -> vm.saveCategoryBudget(catId, mk, limit) },
                onDeleteBudget = { vm.deleteCategoryBudget(it) },
                onBack = { overlay = OverlayRoute.NONE }
            )
            return
        }
        OverlayRoute.RECURRING_BILLS -> {
            RecurringBillsScreen(
                state = state,
                snackbarHostState = snackbarHostState,
                onSaveBill = { vm.saveRecurringBill(it) },
                onMarkPaid = { id, mk -> vm.markRecurringBillPaid(id, mk) },
                onDeleteBill = { vm.deleteRecurringBill(it) },
                onBack = { overlay = OverlayRoute.NONE }
            )
            return
        }
        OverlayRoute.GAMIFICATION -> {
            GamificationScreen(
                state = state,
                snackbarHostState = snackbarHostState,
                onOpenDailyChest = { vm.openDailyChest() },
                onPurchaseOrEquip = { vm.purchaseOrEquipReward(it) },
                onDismissFreezeBanner = { vm.dismissFreezeBanner() },
                onOpenSocial = { overlay = OverlayRoute.SOCIAL },
                onBack = { overlay = OverlayRoute.NONE }
            )
            return
        }
        OverlayRoute.SOCIAL -> {
            SocialScreen(
                state = state,
                socialState = socialState,
                snackbarHostState = snackbarHostState,
                initialTab = socialInitialTab,
                splitBills = splitBills,
                onAuthSucceeded = { vm.onSocialAuthSucceeded() },
                onSignedOut = { vm.onSocialSignedOut() },
                onAddFriendByCode = { code, onDone -> vm.addFriendByCode(code, onDone) },
                onRemoveFriend = { uid -> vm.removeFriend(uid) },
                onRefreshSocial = { vm.refreshSocialData() },
                onUpdateDisplayName = { name -> vm.updateSocialDisplayName(name) },
                onOpenChatWithFriend = { friend ->
                    vm.openChatWithFriend(friend)
                    overlay = OverlayRoute.CHAT_ROOM
                },
                onCreateSplitBill = { title, subtotal, tax, method, participants, onDone ->
                    vm.createSplitBill(title, subtotal, tax, method, participants, originFriendUid = null, onSuccess = onDone)
                },
                onMarkSplitBillWaitingPaid = { bill -> vm.markSplitBillWaitingPaid(bill) },
                onConfirmSplitBillPaid = { bill, pUid, accId -> vm.confirmSplitBillPaid(bill, pUid, accId) },
                onShowToast = { msg -> vm.showInfoToast(msg) },
                onBack = {
                    socialInitialTab = 0
                    overlay = OverlayRoute.NONE
                }
            )
            return
        }
        OverlayRoute.CHAT_ROOM -> {
            val friend = activeChatFriend
            if (friend == null) {
                overlay = OverlayRoute.SOCIAL
                return
            }
            ChatRoomScreen(
                state = state,
                currentUid = socialState.uid,
                friend = friend,
                messages = activeChatMessages,
                errorMessage = chatError,
                snackbarHostState = snackbarHostState,
                onSendText = { msg -> vm.sendChatText(friend.friendUid, msg) },
                onShareMood = { level, label, note -> vm.shareMoodInChat(friend.friendUid, level, label, note) },
                onOpenCreateSplitBill = { showChatSplitBillDialog = true },
                onOpenSplitBillsTab = {
                    vm.closeChat()
                    socialInitialTab = 2
                    overlay = OverlayRoute.SOCIAL
                },
                onBack = {
                    vm.closeChat()
                    socialInitialTab = 1
                    overlay = OverlayRoute.SOCIAL
                }
            )
            if (showChatSplitBillDialog && socialState.isSignedIn) {
                CreateSplitBillDialog(
                    currentUid = socialState.uid,
                    currentDisplayName = socialState.displayName.ifBlank { "Kamu" },
                    friends = socialState.friends,
                    preselectedFriendUid = friend.friendUid,
                    onSubmit = { title, subtotal, tax, method, participants ->
                        vm.createSplitBill(
                            title = title,
                            subtotalAmount = subtotal,
                            taxOrFeeAmount = tax,
                            splitMethod = method,
                            participantsWithShares = participants,
                            originFriendUid = friend.friendUid,
                            onSuccess = { showChatSplitBillDialog = false }
                        )
                    },
                    onDismiss = { showChatSplitBillDialog = false }
                )
            }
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SmallFloatingActionButton(
                        onClick = {
                            val hasPerm = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED
                            if (hasPerm) showVoiceInput = true
                            else audioPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        },
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.testTag("voice_input_fab")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Mic,
                            contentDescription = "Catat transaksi cepat via suara"
                        )
                    }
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
                            onOpenGlobalSearch = { showGlobalSearch = true },
                            onOpenDailySummary = { showDailySummary = true },
                            onOpenMonthlyReport = { overlay = OverlayRoute.MONTHLY_REPORT },
                            onOpenRecurringBills = { overlay = OverlayRoute.RECURRING_BILLS },
                            onMarkBillPaid = { id, mk -> vm.markRecurringBillPaid(id, mk) },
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
                            onEditTransaction = { tx -> editingTransaction = tx },
                            onReviewDraft = { draft ->
                                val txType = if (draft.suggestedType == "PEMASUKAN") {
                                    TransactionType.PEMASUKAN
                                } else {
                                    TransactionType.PENGELUARAN
                                }
                                transactionPrefill = TransactionPrefill(
                                    type = txType,
                                    amount = draft.amount,
                                    title = draft.suggestedTitle,
                                    note = "Dari notifikasi ${draft.sourceAppName}: ${draft.rawText}"
                                )
                                vm.markNotificationDraftSaved(draft.id)
                            },
                            onDismissDraft = { draft -> vm.dismissNotificationDraft(draft.id) },
                            onOpenGamification = { overlay = OverlayRoute.GAMIFICATION },
                            onDismissFreezeBanner = { vm.dismissFreezeBanner() }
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
                            onManageCategories = { overlay = OverlayRoute.MANAGE_CATEGORIES },
                            onOpenMonthlyReport = { overlay = OverlayRoute.MONTHLY_REPORT },
                            onOpenGoalsBudgets = { overlay = OverlayRoute.GOALS_BUDGETS },
                            onOpenRecurringBills = { overlay = OverlayRoute.RECURRING_BILLS },
                            onSaveCustomerNote = { name, phone, note -> vm.saveCustomerNote(name, phone, note) },
                            onExecutePulsaRebalance = { srcId, invId, persId, profit, rPct, iPct, pPct ->
                                vm.executePulsaRebalance(srcId, invId, persId, profit, rPct, iPct, pPct)
                            },
                            onTopUpAgen = {
                                val accs = state.finance.accounts
                                val sourceEwallet = accs.firstOrNull {
                                    it.name.contains("e-wallet", true) ||
                                        it.name.contains("dana", true) ||
                                        it.name.contains("ovo", true) ||
                                        it.name.contains("gopay", true) ||
                                        it.name.contains("shopeepay", true)
                                } ?: accs.firstOrNull { it.type == com.example.core.model.AccountType.PRIBADI }
                                val targetAgen = accs.firstOrNull {
                                    it.type == com.example.core.model.AccountType.BISNIS &&
                                        (it.name.contains("agen", true) || it.name.contains("pulsa", true) || it.name.contains("server", true))
                                } ?: accs.firstOrNull { it.type == com.example.core.model.AccountType.BISNIS }
                                val topUpPreset = state.finance.transferPresets.firstOrNull {
                                    it.transferLabel == com.example.core.model.TransferLabel.SUNTIK_MODAL
                                }
                                transactionPrefill = TransactionPrefill(
                                    type = TransactionType.TRANSFER,
                                    title = "Isi Saldo Agen Pulsa",
                                    accountId = topUpPreset?.fromAccountId?.takeIf { id -> accs.any { it.id == id } } ?: sourceEwallet?.id,
                                    toAccountId = topUpPreset?.toAccountId?.takeIf { id -> accs.any { it.id == id } } ?: targetAgen?.id,
                                    transferLabel = com.example.core.model.TransferLabel.SUNTIK_MODAL,
                                    adminFeeType = topUpPreset?.adminFeeType ?: "PERCENT",
                                    adminFeeInput = if (topUpPreset != null) {
                                        when {
                                            topUpPreset.adminFeeValue <= 0.0 -> ""
                                            topUpPreset.adminFeeType == "FIXED" -> topUpPreset.adminFeeValue.toLong().toString()
                                            topUpPreset.adminFeeValue % 1.0 == 0.0 -> topUpPreset.adminFeeValue.toInt().toString()
                                            else -> topUpPreset.adminFeeValue.toString()
                                        }
                                    } else "0.7"
                                )
                            },
                            onShowToast = { msg -> vm.showInfoToast(msg) },
                            unlockedModules = unlockedModules,
                            onUnlockModule = { key -> unlockedModules = unlockedModules + key },
                            onDismissTip = { vm.markTooltipSeen("FINANCE") }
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
                            onMarkVacationLeave = { isoDate, reason -> vm.markDayAsVacationLeave(isoDate, reason) },
                            onDeleteHabit = { vm.deleteHabit(it) },
                            onDismissTip = { vm.markTooltipSeen("ACTIVITY") },
                            onOpenGamification = { overlay = OverlayRoute.GAMIFICATION },
                            onOpenDailyChest = { vm.openDailyChest() },
                            onDismissFreezeBanner = { vm.dismissFreezeBanner() }
                        )
                        MainTab.JOURNAL -> {
                            val isJournalLocked = state.prefs.lockJournal &&
                                state.prefs.pinHash.isNotBlank() &&
                                "JOURNAL" !in unlockedModules
                            if (isJournalLocked) {
                                AppLockGateScreen(
                                    pinHash = state.prefs.pinHash,
                                    pinSalt = state.prefs.pinSalt,
                                    biometricEnabled = state.prefs.isBiometricEnabled,
                                    title = "Jurnal Terkunci",
                                    subtitle = "Verifikasi PIN / Sidik Jari untuk membuka jurnal pribadi",
                                    onUnlocked = { unlockedModules = unlockedModules + "JOURNAL" },
                                    onCancel = { currentTab = MainTab.HOME }
                                )
                            } else {
                                JournalScreen(
                                    state = state,
                                    onSaveJournal = { id, date, title, content, gratitude, mood, tags ->
                                        vm.saveJournal(id, date, title, content, gratitude, mood, tags)
                                    },
                                    onDeleteJournal = { vm.deleteJournal(it) },
                                    onExportJournals = { entries, slug, asMd ->
                                        vm.exportJournals(entries, slug, asMd)
                                    },
                                    onImportJournals = { uri -> vm.importJournals(uri) },
                                    onDismissTip = { vm.markTooltipSeen("JOURNAL") }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showGlobalSearch) {
        GlobalSearchSheet(
            state = state,
            onJumpFinance = { subTab ->
                financeSubTab = subTab
                currentTab = MainTab.FINANCE
            },
            onJumpJournal = { currentTab = MainTab.JOURNAL },
            onDismiss = { showGlobalSearch = false }
        )
    }

    if (showDailySummary) {
        DailySummarySheet(
            state = state,
            onInsertToJournal = { summary ->
                vm.insertDailySummaryToJournal(summary)
                showDailySummary = false
            },
            onCopied = { vm.showInfoToast("Rekap hari ini disalin.") },
            onDismiss = { showDailySummary = false }
        )
    }

    if (showVoiceInput) {
        VoiceInputDialog(
            accounts = state.finance.accounts,
            onResult = { parsed ->
                showVoiceInput = false
                transactionPrefill = TransactionPrefill(
                    type = parsed.type,
                    amount = parsed.amount,
                    title = parsed.title,
                    accountId = parsed.matchedAccountId,
                    note = "Dari suara: \"${parsed.rawTranscript}\""
                )
            },
            onDismiss = { showVoiceInput = false }
        )
    }

    if (quickAddMode != null || editingTransaction != null || transactionPrefill != null) {
        QuickAddSheet(
            state = state,
            initialMode = quickAddMode ?: QuickAddMode.TRANSACTION,
            editingTransaction = editingTransaction,
            transactionPrefill = transactionPrefill,
            vm = vm,
            onDismiss = {
                quickAddMode = null
                editingTransaction = null
                transactionPrefill = null
            }
        )
    }
}
