package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.model.ThemeMode
import com.example.core.model.TransactionType
import com.example.notification.SocialNotificationHelper
import com.example.ui.activity.ActivityScreen
import com.example.ui.components.AppUpdateDialog
import com.example.ui.components.FastSwipeableSnackbarHost
import com.example.ui.components.HomeCoachMarksOverlay
import com.example.ui.components.QuickAddMode
import com.example.ui.components.QuickAddSheet
import com.example.ui.components.TransactionPrefill
import com.example.ui.components.VoiceInputDialog
import com.example.ui.finance.FinanceScreen
import com.example.ui.finance.GoalsBudgetsScreen
import com.example.ui.finance.MonthlyReportScreen
import com.example.ui.finance.RecurringBillsScreen
import com.example.ui.gamification.DailyChestClaimDialog
import com.example.ui.gamification.GamificationScreen
import com.example.ui.gamification.RewardShopDialog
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
import kotlinx.coroutines.flow.collectLatest

private enum class MainTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME("home", "Home", Icons.Filled.Home, Icons.Outlined.Home),
    FINANCE("finance", "Keuangan", Icons.Filled.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet),
    ACTIVITY("activity", "Aktivitas", Icons.Filled.CalendarMonth, Icons.Outlined.CalendarMonth),
    JOURNAL("journal", "Jurnal", Icons.Filled.Book, Icons.Outlined.Book),
    SOCIAL("social", "Sosial", Icons.Filled.Group, Icons.Outlined.Group)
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
    private val pendingSocialRoute = mutableStateOf<String?>(null)
    private val pendingSocialFriendUid = mutableStateOf<String?>(null)
    private val pendingSocialFriendName = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        consumeIntentExtras(intent)
        val container = (application as LifeLedgerApp).container

        setContent {
            val vm: LifeLedgerViewModel = viewModel(factory = LifeLedgerViewModel.factory(container))
            val state by vm.uiState.collectAsStateWithLifecycle()
            val socialState by vm.socialState.collectAsStateWithLifecycle()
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
                val requiresOnboarding = state.isLoaded && !state.prefs.hasCompletedOnboarding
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
                                isAlreadySignedIn = socialState.isSignedIn,
                                onGoogleAuthSucceeded = { vm.onSocialAuthSucceeded() },
                                onStartDemoMode = { vm.startDemoMode() },
                                onCompleteCleanSetup = { pulsaOn, investOn, socialOn, loadEmptyCategories ->
                                    vm.completeOnboarding(pulsaOn, investOn, socialOn, loadEmptyCategories)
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
                            onConsumeOpenDailySummary = { pendingOpenDailySummary.value = false },
                            pendingSocialRoute = pendingSocialRoute.value,
                            pendingSocialFriendUid = pendingSocialFriendUid.value,
                            pendingSocialFriendName = pendingSocialFriendName.value,
                            onConsumeSocialDeepLink = {
                                pendingSocialRoute.value = null
                                pendingSocialFriendUid.value = null
                                pendingSocialFriendName.value = null
                            }
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        consumeIntentExtras(intent)
    }

    private fun consumeIntentExtras(intent: Intent?) {
        intent ?: return
        intent.getStringExtra(EXTRA_QUICK_ADD_MODE)?.let {
            pendingQuickAddExtra.value = it
        }
        if (intent.getBooleanExtra(EXTRA_OPEN_DAILY_SUMMARY, false)) {
            pendingOpenDailySummary.value = true
        }
        intent.getStringExtra(EXTRA_OPEN_SOCIAL_ROUTE)?.let { route ->
            pendingSocialRoute.value = route
            pendingSocialFriendUid.value = intent.getStringExtra(EXTRA_FRIEND_UID)
            pendingSocialFriendName.value = intent.getStringExtra(EXTRA_FRIEND_NAME)
        }
    }

    companion object {
        const val EXTRA_QUICK_ADD_MODE = "com.example.lifeledger.EXTRA_QUICK_ADD_MODE"
        const val EXTRA_OPEN_DAILY_SUMMARY = "com.example.lifeledger.EXTRA_OPEN_DAILY_SUMMARY"
        const val EXTRA_OPEN_SOCIAL_ROUTE = "com.example.lifeledger.EXTRA_OPEN_SOCIAL_ROUTE"
        const val EXTRA_FRIEND_UID = "com.example.lifeledger.EXTRA_FRIEND_UID"
        const val EXTRA_FRIEND_NAME = "com.example.lifeledger.EXTRA_FRIEND_NAME"
    }
}

@Composable
private fun LifeLedgerRootScaffold(
    vm: LifeLedgerViewModel,
    isDarkActive: Boolean,
    pendingQuickAddExtra: String?,
    onConsumeQuickAddExtra: () -> Unit,
    pendingOpenDailySummary: Boolean,
    onConsumeOpenDailySummary: () -> Unit,
    pendingSocialRoute: String?,
    pendingSocialFriendUid: String?,
    pendingSocialFriendName: String?,
    onConsumeSocialDeepLink: () -> Unit
) {
    val context = LocalContext.current
    val state by vm.uiState.collectAsStateWithLifecycle()
    val socialState by vm.socialState.collectAsStateWithLifecycle()
    val splitBills by vm.splitBills.collectAsStateWithLifecycle()
    val chatSummaries by vm.chatSummaries.collectAsStateWithLifecycle()
    val activeChatFriend by vm.activeChatFriend.collectAsStateWithLifecycle()
    val activeChatMessages by vm.activeChatMessages.collectAsStateWithLifecycle()
    val pendingChatUploads by vm.pendingChatUploads.collectAsStateWithLifecycle()
    val dailyMoments by vm.dailyMoments.collectAsStateWithLifecycle()
    val isUploadingMoment by vm.isUploadingMoment.collectAsStateWithLifecycle()
    val momentUploadProgress by vm.momentUploadProgress.collectAsStateWithLifecycle()
    val friendLastReadAtMillis by vm.friendLastReadAtMillis.collectAsStateWithLifecycle()
    val chatError by vm.chatError.collectAsStateWithLifecycle()
    val pulsaImportReport by vm.pulsaImportReport.collectAsStateWithLifecycle()
    val showPulsaPriceReview by vm.showPulsaPriceReview.collectAsStateWithLifecycle()
    val chestClaimResult by vm.chestClaimResult.collectAsStateWithLifecycle()
    val availableUpdate by vm.availableUpdate.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var currentTab by rememberSaveable { mutableStateOf(MainTab.HOME) }
    val visibleTabs = remember(state.prefs.moduleSocialEnabled) {
        MainTab.entries.filter { it != MainTab.SOCIAL || state.prefs.moduleSocialEnabled }
    }
    LaunchedEffect(state.prefs.moduleSocialEnabled) {
        if (!state.prefs.moduleSocialEnabled && currentTab == MainTab.SOCIAL) {
            currentTab = MainTab.HOME
        }
    }
    var financeSubTab by rememberSaveable { mutableIntStateOf(0) }
    var activitySubTab by rememberSaveable { mutableIntStateOf(0) }
    var socialInitialTab by rememberSaveable { mutableIntStateOf(0) }
    val socialListState = rememberLazyListState()
    var chatReturnOverlay by rememberSaveable { mutableStateOf(OverlayRoute.NONE) }
    var gamificationInitialTab by rememberSaveable { mutableIntStateOf(0) }
    var overlay by rememberSaveable { mutableStateOf(OverlayRoute.NONE) }
    var showGlobalSearch by remember { mutableStateOf(false) }
    var showDailySummary by remember { mutableStateOf(false) }
    var showVoiceInput by remember { mutableStateOf(false) }
    var showChatSplitBillDialog by remember { mutableStateOf(false) }
    var showChatShareSheet by remember { mutableStateOf(false) }
    var showGlobalShareSheet by remember { mutableStateOf(false) }
    var globalShareDefaultToStatus by remember { mutableStateOf(false) }
    var showTransferSaldoSheet by remember { mutableStateOf(false) }
    var transferPreselectedFriend by remember { mutableStateOf<com.example.data.social.RemoteFriendEntry?>(null) }
    var globalShareInitialCard by remember { mutableStateOf<com.example.data.social.ShareableAppCard?>(null) }
    var showRewardShopDialog by remember { mutableStateOf(false) }
    var showExitDemoConfirm by remember { mutableStateOf(false) }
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

    LaunchedEffect(pendingSocialRoute, pendingSocialFriendUid, socialState.isSignedIn, socialState.acceptedRequestUids) {
        when (pendingSocialRoute) {
            SocialNotificationHelper.ROUTE_FRIEND_REQUESTS -> {
                socialInitialTab = 1
                if (state.prefs.moduleSocialEnabled) {
                    overlay = OverlayRoute.NONE
                    currentTab = MainTab.SOCIAL
                } else {
                    overlay = OverlayRoute.SOCIAL
                }
                onConsumeSocialDeepLink()
            }
            SocialNotificationHelper.ROUTE_CHAT -> {
                val targetUid = pendingSocialFriendUid.orEmpty()
                if (!socialState.isSignedIn) {
                    socialInitialTab = 1
                    overlay = OverlayRoute.SOCIAL
                    onConsumeSocialDeepLink()
                } else if (targetUid.isNotBlank()) {
                    val opened = vm.openChatByFriendUidDirect(
                        friendUid = targetUid,
                        fallbackName = pendingSocialFriendName.orEmpty()
                    )
                    if (opened) {
                        overlay = OverlayRoute.CHAT_ROOM
                    } else {
                        socialInitialTab = 1
                        if (state.prefs.moduleSocialEnabled) {
                            overlay = OverlayRoute.NONE
                            currentTab = MainTab.SOCIAL
                        } else {
                            overlay = OverlayRoute.SOCIAL
                        }
                    }
                    onConsumeSocialDeepLink()
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        vm.toastMessage.collectLatest { message ->
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message)
        }
    }

    // Global modal dialogs (work across overlays and main tabs)
    availableUpdate?.let { updateInfo ->
        AppUpdateDialog(
            info = updateInfo,
            onDownloadClick = { url ->
                val opened = runCatching {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                }.isSuccess
                if (!opened) {
                    vm.showInfoToast("Tidak dapat membuka tautan update. Periksa URL atau browser.")
                }
            },
            onDismiss = { vm.dismissUpdateDialog() }
        )
    }

    chestClaimResult?.let { result ->
        DailyChestClaimDialog(
            result = result,
            onDismiss = { vm.dismissChestClaimDialog() }
        )
    }

    if (showRewardShopDialog) {
        RewardShopDialog(
            coins = state.gamification.profile.coins,
            streakFreezes = state.gamification.profile.streakFreezes,
            onBuyFreeze = { vm.buyStreakFreeze() },
            onOpenFullShop = {
                gamificationInitialTab = 1
                overlay = OverlayRoute.GAMIFICATION
            },
            onDismiss = { showRewardShopDialog = false }
        )
    }

    if (showExitDemoConfirm) {
        AlertDialog(
            onDismissRequest = { showExitDemoConfirm = false },
            title = { Text("Mulai dengan Akun Asli?") },
            text = {
                Text("Semua data contoh di Mode Demo akan dihapus bersih, lalu kamu akan diarahkan ke layar masuk akun Google untuk memulai database kosong.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showExitDemoConfirm = false
                        overlay = OverlayRoute.NONE
                        vm.exitDemoModeAndStartFresh()
                    },
                    modifier = Modifier.testTag("confirm_exit_demo_button")
                ) {
                    Text("Ya, Mulai Bersih")
                }
            },
            dismissButton = {
                TextButton(onClick = { showExitDemoConfirm = false }) {
                    Text("Batal")
                }
            }
        )
    }

    // Secondary overlay screens (Settings & Custom Managers)
    when (overlay) {
        OverlayRoute.SETTINGS -> {
            Scaffold(
                snackbarHost = { FastSwipeableSnackbarHost(snackbarHostState) },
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
                    onExitDemoMode = { showExitDemoConfirm = true },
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
                initialTab = gamificationInitialTab,
                onBack = {
                    gamificationInitialTab = 0
                    overlay = OverlayRoute.NONE
                }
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
                chatSummaries = chatSummaries,
                dailyMoments = dailyMoments,
                isUploadingMoment = isUploadingMoment,
                momentUploadProgress = momentUploadProgress,
                onPostDailyMoment = { uri, caption, onDone -> vm.postDailyMoment(uri, caption, onDone) },
                onOpenShareMomentForStatus = {
                    globalShareInitialCard = null
                    globalShareDefaultToStatus = true
                    showGlobalShareSheet = true
                },
                onToggleMomentReaction = { moment, emoji -> vm.toggleMomentReaction(moment, emoji) },
                onReplyToDailyMoment = { moment, text -> vm.replyToDailyMoment(moment, text) },
                onMarkMomentViewed = { moment -> vm.markMomentViewed(moment) },
                onDeleteDailyMoment = { moment -> vm.deleteDailyMoment(moment) },
                onAuthSucceeded = { vm.onSocialAuthSucceeded() },
                onSignedOut = { vm.onSocialSignedOut() },
                onAddFriendByCode = { code, onDone -> vm.addFriendByCode(code, onDone) },
                onSendFriendRequest = { query, onDone -> vm.sendFriendRequest(query, onDone) },
                onAcceptFriendRequest = { req -> vm.acceptFriendRequest(req) },
                onRejectFriendRequest = { req -> vm.rejectFriendRequest(req) },
                onCancelFriendRequest = { req -> vm.cancelFriendRequest(req) },
                onSyncFcmToken = { vm.syncFcmToken() },
                onRemoveFriend = { uid -> vm.removeFriend(uid) },
                onRefreshSocial = { vm.refreshSocialData() },
                onUpdateDisplayName = { name -> vm.updateSocialDisplayName(name) },
                onOpenChatWithFriend = { friend ->
                    if (vm.openChatWithFriend(friend)) {
                        chatReturnOverlay = OverlayRoute.SOCIAL
                        overlay = OverlayRoute.CHAT_ROOM
                    }
                },
                onCreateSplitBill = { title, subtotal, tax, method, participants, onDone ->
                    vm.createSplitBill(title, subtotal, tax, method, participants, originFriendUid = null, onSuccess = onDone)
                },
                onMarkSplitBillWaitingPaid = { bill -> vm.markSplitBillWaitingPaid(bill) },
                onConfirmSplitBillPaid = { bill, pUid, accId -> vm.confirmSplitBillPaid(bill, pUid, accId) },
                onDeleteSplitBill = { bill -> vm.deleteSplitBill(bill) },
                onShowToast = { msg -> vm.showInfoToast(msg) },
                onBack = {
                    overlay = OverlayRoute.NONE
                },
                listState = socialListState,
                selectedTabOverride = socialInitialTab,
                onSelectedTabChange = { socialInitialTab = it }
            )
            return
        }
        OverlayRoute.CHAT_ROOM -> {
            val friend = activeChatFriend
            if (friend == null) {
                if (chatReturnOverlay == OverlayRoute.NONE) currentTab = MainTab.SOCIAL
                overlay = chatReturnOverlay
                return
            }
            ChatRoomScreen(
                state = state,
                currentUid = socialState.uid,
                friend = friend,
                messages = activeChatMessages,
                splitBills = splitBills,
                pendingUploads = pendingChatUploads,
                errorMessage = chatError,
                onDismissError = { vm.clearChatError() },
                friendLastReadAtMillis = friendLastReadAtMillis,
                snackbarHostState = snackbarHostState,
                onSendText = { msg, replyTo -> vm.sendChatText(friend.friendUid, msg, replyTo) },
                onSendSticker = { stickerId -> vm.sendChatSticker(friend.friendUid, stickerId) },
                onSendCustomSticker = { sticker -> vm.sendChatCustomSticker(friend.friendUid, sticker) },
                onSendImage = { uri, caption -> vm.sendChatImage(friend.friendUid, uri, caption) },
                onSendVoiceNote = { file, dur -> vm.sendChatVoiceNote(friend.friendUid, file, dur) },
                onToggleReaction = { msg, emoji -> vm.toggleChatMessageReaction(friend.friendUid, msg, emoji) },
                onEditMessage = { msg, newText -> vm.editChatMessage(friend.friendUid, msg, newText) },
                onDeleteMessage = { msg -> vm.deleteChatMessage(friend.friendUid, msg) },
                onDeleteSplitBill = { bill -> vm.deleteSplitBill(bill) },
                onShareMood = { level, label, note -> vm.shareMoodInChat(friend.friendUid, level, label, note) },
                onOpenCreateSplitBill = { showChatSplitBillDialog = true },
                onOpenTransferSaldo = {
                    transferPreselectedFriend = friend
                    showTransferSaldoSheet = true
                },
                onAcceptTransfer = { msg, acc -> vm.acceptFriendTransfer(msg, acc) },
                onDeclineTransfer = { msg -> vm.declineFriendTransfer(msg) },
                onOpenShareAppData = { showChatShareSheet = true },
                onOpenSplitBillsTab = {
                    vm.closeChat()
                    socialInitialTab = 2
                    if (chatReturnOverlay == OverlayRoute.NONE) currentTab = MainTab.SOCIAL
                    overlay = chatReturnOverlay
                },
                onShowToast = { msg -> vm.showInfoToast(msg) },
                onBack = {
                    vm.closeChat()
                    if (chatReturnOverlay == OverlayRoute.NONE) currentTab = MainTab.SOCIAL
                    overlay = chatReturnOverlay
                }
            )
            if (showChatSplitBillDialog && socialState.isSignedIn) {
                CreateSplitBillDialog(
                    currentUid = socialState.uid,
                    currentDisplayName = socialState.displayName.ifBlank { "Kamu" },
                    friends = socialState.friends.filter { it.friendUid in socialState.acceptedRequestUids },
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
            if (showChatShareSheet) {
                com.example.ui.social.ShareAppDataBottomSheet(
                    state = state,
                    socialState = socialState,
                    preselectedFriend = friend,
                    onOpenTransferSaldo = {
                        showChatShareSheet = false
                        transferPreselectedFriend = friend
                        showTransferSaldoSheet = true
                    },
                    onSendToChat = { targetUid, card, note ->
                        vm.sendChatAppCard(targetUid, card, note) {
                            showChatShareSheet = false
                        }
                    },
                    onPostToStatus = { card, caption ->
                        vm.postAppCardDailyMoment(card, caption) {
                            showChatShareSheet = false
                        }
                    },
                    onDismiss = { showChatShareSheet = false }
                )
            }
            if (showTransferSaldoSheet && socialState.isSignedIn) {
                com.example.ui.social.TransferSaldoBottomSheet(
                    friends = socialState.friends.filter { it.friendUid in socialState.acceptedRequestUids },
                    accounts = state.finance.accounts,
                    preselectedFriend = transferPreselectedFriend ?: friend,
                    onSubmitTransfer = { targetFriend, amount, sourceAccount, note ->
                        vm.sendFriendTransfer(targetFriend, amount, sourceAccount, note) {
                            showTransferSaldoSheet = false
                            transferPreselectedFriend = null
                        }
                    },
                    onDismiss = {
                        showTransferSaldoSheet = false
                        transferPreselectedFriend = null
                    }
                )
            }
            return
        }
        OverlayRoute.NONE -> Unit
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = {
                FastSwipeableSnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.padding(bottom = 12.dp)
                )
            },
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
                        visibleTabs.forEach { tab ->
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
                                label = {
                                    Text(
                                        text = tab.label,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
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
                        visibleTabs.forEach { tab ->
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

                AnimatedContent(
                    targetState = currentTab,
                    transitionSpec = {
                        val forward = targetState.ordinal >= initialState.ordinal
                        val enter = fadeIn(tween(220)) + slideInHorizontally(tween(220)) { width ->
                            if (forward) width / 16 else -width / 16
                        }
                        val exit = fadeOut(tween(180)) + slideOutHorizontally(tween(180)) { width ->
                            if (forward) -width / 16 else width / 16
                        }
                        enter togetherWith exit
                    },
                    label = "main_tab"
                ) { tab ->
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
                            onOpenGamification = {
                                gamificationInitialTab = 0
                                overlay = OverlayRoute.GAMIFICATION
                            },
                            onOpenDailyChest = { vm.openDailyChest() },
                            onDismissFreezeBanner = { vm.dismissFreezeBanner() },
                            onExitDemoMode = { showExitDemoConfirm = true }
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
                            onOpenRewardShopDialog = { showRewardShopDialog = true },
                            onSaveHabitAlarm = { habit, timeHm, enabled, daysCsv, sound, vibrate ->
                                vm.saveHabitAlarm(habit, timeHm, enabled, daysCsv, sound, vibrate)
                            },
                            onMarkVacationLeave = { isoDate, reason -> vm.markDayAsVacationLeave(isoDate, reason) },
                            onDeleteHabit = { vm.deleteHabit(it) },
                            onDismissTip = { vm.markTooltipSeen("ACTIVITY") },
                            onOpenGamification = {
                                gamificationInitialTab = 0
                                overlay = OverlayRoute.GAMIFICATION
                            },
                            onOpenDailyChest = { vm.openDailyChest() },
                            onDismissFreezeBanner = { vm.dismissFreezeBanner() },
                            onShareCard = { card ->
                                globalShareInitialCard = card
                                showGlobalShareSheet = true
                            }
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
                                    onDismissTip = { vm.markTooltipSeen("JOURNAL") },
                                    onShareCard = { card ->
                                        globalShareInitialCard = card
                                        showGlobalShareSheet = true
                                    }
                                )
                            }
                        }
                        MainTab.SOCIAL -> {
                            SocialScreen(
                                state = state,
                                socialState = socialState,
                                snackbarHostState = snackbarHostState,
                                initialTab = socialInitialTab,
                                splitBills = splitBills,
                                chatSummaries = chatSummaries,
                                dailyMoments = dailyMoments,
                                isUploadingMoment = isUploadingMoment,
                                momentUploadProgress = momentUploadProgress,
                                onPostDailyMoment = { uri, caption, onDone -> vm.postDailyMoment(uri, caption, onDone) },
                                onOpenShareMomentForStatus = {
                                    globalShareInitialCard = null
                                    globalShareDefaultToStatus = true
                                    showGlobalShareSheet = true
                                },
                                onToggleMomentReaction = { moment, emoji -> vm.toggleMomentReaction(moment, emoji) },
                                onReplyToDailyMoment = { moment, text -> vm.replyToDailyMoment(moment, text) },
                                onMarkMomentViewed = { moment -> vm.markMomentViewed(moment) },
                                onDeleteDailyMoment = { moment -> vm.deleteDailyMoment(moment) },
                                onAuthSucceeded = { vm.onSocialAuthSucceeded() },
                                onSignedOut = { vm.onSocialSignedOut() },
                                onAddFriendByCode = { code, onDone -> vm.addFriendByCode(code, onDone) },
                                onSendFriendRequest = { query, onDone -> vm.sendFriendRequest(query, onDone) },
                                onAcceptFriendRequest = { req -> vm.acceptFriendRequest(req) },
                                onRejectFriendRequest = { req -> vm.rejectFriendRequest(req) },
                                onCancelFriendRequest = { req -> vm.cancelFriendRequest(req) },
                                onSyncFcmToken = { vm.syncFcmToken() },
                                onRemoveFriend = { uid -> vm.removeFriend(uid) },
                                onRefreshSocial = { vm.refreshSocialData() },
                                onUpdateDisplayName = { name -> vm.updateSocialDisplayName(name) },
                                onOpenChatWithFriend = { friend ->
                                    if (vm.openChatWithFriend(friend)) {
                                        chatReturnOverlay = OverlayRoute.NONE
                                        overlay = OverlayRoute.CHAT_ROOM
                                    }
                                },
                                onCreateSplitBill = { title, subtotal, tax, method, participants, onDone ->
                                    vm.createSplitBill(title, subtotal, tax, method, participants, originFriendUid = null, onSuccess = onDone)
                                },
                                onMarkSplitBillWaitingPaid = { bill -> vm.markSplitBillWaitingPaid(bill) },
                                onConfirmSplitBillPaid = { bill, pUid, accId -> vm.confirmSplitBillPaid(bill, pUid, accId) },
                                onDeleteSplitBill = { bill -> vm.deleteSplitBill(bill) },
                                onShowToast = { msg -> vm.showInfoToast(msg) },
                                onBack = { currentTab = MainTab.HOME },
                                embeddedInTab = true,
                                listState = socialListState,
                                selectedTabOverride = socialInitialTab,
                                onSelectedTabChange = { socialInitialTab = it }
                            )
                        }
                    }
                }
            }
        }

        val shouldShowHomeCoachMarks = state.isLoaded &&
            currentTab == MainTab.HOME &&
            overlay == OverlayRoute.NONE &&
            !state.prefs.isDemoMode &&
            !state.prefs.homeCoachMarksSeen &&
            quickAddMode == null &&
            editingTransaction == null &&
            transactionPrefill == null &&
            !showGlobalSearch &&
            !showDailySummary &&
            !showVoiceInput &&
            availableUpdate == null

        if (shouldShowHomeCoachMarks) {
            HomeCoachMarksOverlay(
                showSocialStep = state.prefs.moduleSocialEnabled,
                onFinish = { vm.markHomeCoachMarksSeen() }
            )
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

    if (showGlobalShareSheet) {
        com.example.ui.social.ShareAppDataBottomSheet(
            state = state,
            socialState = socialState,
            initialCard = globalShareInitialCard,
            defaultToStatus = globalShareDefaultToStatus,
            onOpenTransferSaldo = {
                showGlobalShareSheet = false
                globalShareInitialCard = null
                globalShareDefaultToStatus = false
                transferPreselectedFriend = null
                showTransferSaldoSheet = true
            },
            onSendToChat = { targetUid, card, note ->
                vm.sendChatAppCard(targetUid, card, note) {
                    showGlobalShareSheet = false
                    globalShareInitialCard = null
                    globalShareDefaultToStatus = false
                }
            },
            onPostToStatus = { card, caption ->
                vm.postAppCardDailyMoment(card, caption) {
                    showGlobalShareSheet = false
                    globalShareInitialCard = null
                    globalShareDefaultToStatus = false
                }
            },
            onDismiss = {
                showGlobalShareSheet = false
                globalShareInitialCard = null
                globalShareDefaultToStatus = false
            }
        )
    }

    if (showTransferSaldoSheet && socialState.isSignedIn) {
        com.example.ui.social.TransferSaldoBottomSheet(
            friends = socialState.friends.filter { it.friendUid in socialState.acceptedRequestUids },
            accounts = state.finance.accounts,
            preselectedFriend = transferPreselectedFriend,
            onSubmitTransfer = { targetFriend, amount, sourceAccount, note ->
                vm.sendFriendTransfer(targetFriend, amount, sourceAccount, note) {
                    showTransferSaldoSheet = false
                    transferPreselectedFriend = null
                }
            },
            onDismiss = {
                showTransferSaldoSheet = false
                transferPreselectedFriend = null
            }
        )
    }
}
