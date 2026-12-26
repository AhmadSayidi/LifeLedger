package com.example.ui.social

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Done
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.core.util.formatTimeOnly
import com.example.data.social.ChatStickerPack
import com.example.data.social.LeaderboardEntry
import com.example.data.social.RemoteChatSummary
import com.example.data.social.RemoteDailyMoment
import com.example.data.social.RemoteFriendEntry
import com.example.data.social.RemoteFriendRequest
import com.example.data.social.RemoteSplitBill
import com.example.data.social.SocialConstants
import com.example.data.social.SocialUiState
import com.example.data.social.SocialUtils
import com.example.data.social.onGoogleSignInClicked
import com.example.data.social.shareSplitBillViaWhatsApp
import com.example.data.social.signOutGoogleAccount
import com.example.domain.usecase.GamificationEngine
import com.example.notification.SocialNotificationHelper
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FastSwipeableSnackbarHost
import com.example.ui.components.LedgerCard
import com.example.ui.components.StatusPill
import com.example.ui.state.MainUiState
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun SocialScreen(
    state: MainUiState,
    socialState: SocialUiState,
    snackbarHostState: SnackbarHostState,
    initialTab: Int = 0,
    splitBills: List<RemoteSplitBill> = emptyList(),
    chatSummaries: List<RemoteChatSummary> = emptyList(),
    dailyMoments: List<RemoteDailyMoment> = emptyList(),
    isUploadingMoment: Boolean = false,
    momentUploadProgress: Float = 0f,
    onPostDailyMoment: (Uri, String, () -> Unit) -> Unit = { _, _, _ -> },
    onOpenShareMomentForStatus: () -> Unit = {},
    onToggleMomentReaction: (RemoteDailyMoment, String) -> Unit = { _, _ -> },
    onReplyToDailyMoment: (RemoteDailyMoment, String) -> Unit = { _, _ -> },
    onMarkMomentViewed: (RemoteDailyMoment) -> Unit = {},
    onDeleteDailyMoment: (RemoteDailyMoment) -> Unit = {},
    onAuthSucceeded: () -> Unit,
    onSignedOut: () -> Unit,
    onAddFriendByCode: (String, () -> Unit) -> Unit,
    onSendFriendRequest: (String, () -> Unit) -> Unit = onAddFriendByCode,
    onAcceptFriendRequest: (RemoteFriendRequest) -> Unit = {},
    onRejectFriendRequest: (RemoteFriendRequest) -> Unit = {},
    onCancelFriendRequest: (RemoteFriendRequest) -> Unit = {},
    onSyncFcmToken: () -> Unit = {},
    onRemoveFriend: (String) -> Unit,
    onRefreshSocial: () -> Unit,
    onUpdateDisplayName: (String) -> Unit,
    onOpenChatWithFriend: (RemoteFriendEntry) -> Unit = {},
    onCreateSplitBill: (
        title: String,
        subtotal: Long,
        taxOrFee: Long,
        splitMethod: String,
        participantsWithShares: Map<String, Pair<String, Long>>,
        onSuccess: () -> Unit
    ) -> Unit = { _, _, _, _, _, _ -> },
    onMarkSplitBillWaitingPaid: (RemoteSplitBill) -> Unit = {},
    onConfirmSplitBillPaid: (RemoteSplitBill, String, Long?) -> Unit = { _, _, _ -> },
    onDeleteSplitBill: (RemoteSplitBill) -> Unit = {},
    onShowToast: (String) -> Unit,
    onBack: () -> Unit,
    embeddedInTab: Boolean = false,
    listState: LazyListState = rememberLazyListState(),
    selectedTabOverride: Int? = null,
    onSelectedTabChange: ((Int) -> Unit)? = null
) {
    if (!embeddedInTab) {
        BackHandler { onBack() }
    }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    // 0 = Semua (Chat List), 1 = Teman, 2 = Bill, 3 = XP
    var localSelectedTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 3)) }
    val selectedTab = (selectedTabOverride ?: localSelectedTab).coerceIn(0, 3)
    fun selectTab(tab: Int) {
        val safe = tab.coerceIn(0, 3)
        if (onSelectedTabChange != null) {
            onSelectedTabChange(safe)
        } else {
            localSelectedTab = safe
        }
    }
    var isSigningIn by remember { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var friendQueryInput by remember { mutableStateOf("") }
    var showAddFriendDialog by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var openStoryTrigger by remember { mutableIntStateOf(0) }
    var showEditNameDialog by remember { mutableStateOf(false) }
    var nameDraft by remember { mutableStateOf("") }
    var pendingDeleteFriend by remember { mutableStateOf<RemoteFriendEntry?>(null) }
    var showCreateSplitBill by remember { mutableStateOf(false) }
    var showPrivacyInfoDialog by remember { mutableStateOf(false) }
    var hasNotifPermission by remember {
        mutableStateOf(SocialNotificationHelper.canPostNotifications(context))
    }
    var hasPromptedNotif by rememberSaveable { mutableStateOf(false) }
    val notifPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPermission = granted
        if (granted) {
            onSyncFcmToken()
            onShowToast("Notifikasi chat & permintaan teman diaktifkan.")
        }
    }

    LaunchedEffect(socialState.isSignedIn) {
        if (socialState.isSignedIn) {
            onSyncFcmToken()
        }
        hasNotifPermission = SocialNotificationHelper.canPostNotifications(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotifPermission && !hasPromptedNotif) {
            hasPromptedNotif = true
            notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val acceptedFriends = remember(
        socialState.friends,
        socialState.acceptedRequests,
        socialState.acceptedRequestUids,
        socialState.uid
    ) {
        val fromDocs = socialState.friends.filter { it.friendUid in socialState.acceptedRequestUids }
        val existingUids = fromDocs.map { it.friendUid }.toSet()
        val fromRequests = socialState.acceptedRequests.mapNotNull { req ->
            val otherUid = if (req.fromUid == socialState.uid) req.toUid else req.fromUid
            if (otherUid.isBlank() || otherUid in existingUids) return@mapNotNull null
            val otherName = if (req.fromUid == socialState.uid) req.toName else req.fromName
            val otherCode = if (req.fromUid == socialState.uid) req.toFriendCode else req.fromFriendCode
            RemoteFriendEntry(
                friendUid = otherUid,
                friendCode = otherCode,
                displayName = otherName.ifBlank { otherCode.ifBlank { "Teman" } },
                status = SocialConstants.REQ_ACCEPTED
            )
        }
        fromDocs + fromRequests
    }
    val legacyUnverifiedFriends = remember(socialState.friends, socialState.acceptedRequestUids) {
        socialState.friends.filter { it.friendUid !in socialState.acceptedRequestUids }
    }

    val gProfile = state.gamification.profile
    val localLevelInfo = remember(gProfile.totalXp) {
        GamificationEngine.computeLevelProgress(gProfile.totalXp)
    }
    val personalBest = remember(gProfile, state.gamification.events) {
        GamificationEngine.computePersonalBest(gProfile, state.gamification.events)
    }
    val currentWeekKey = remember { SocialUtils.currentIsoWeekKey() }

    val leaderboard = remember(
        socialState.isSignedIn,
        socialState.uid,
        socialState.friendCode,
        socialState.displayName,
        socialState.friends,
        localLevelInfo.level,
        gProfile.totalXp,
        gProfile.currentAppStreak,
        personalBest.xpThisWeek,
        currentWeekKey
    ) {
        val entries = mutableListOf<LeaderboardEntry>()
        if (socialState.isSignedIn) {
            entries.add(
                LeaderboardEntry(
                    uid = socialState.uid,
                    friendCode = socialState.friendCode.ifBlank { "-" },
                    displayName = socialState.displayName.ifBlank { "Kamu" },
                    level = localLevelInfo.level,
                    totalXp = gProfile.totalXp,
                    weeklyXp = personalBest.xpThisWeek,
                    currentStreak = gProfile.currentAppStreak,
                    isCurrentUser = true
                )
            )
        }
        socialState.friends.forEach { friend ->
            entries.add(
                LeaderboardEntry(
                    uid = friend.friendUid,
                    friendCode = friend.friendCode,
                    displayName = friend.displayName.ifBlank { friend.friendCode },
                    level = friend.level.toInt().coerceAtLeast(1),
                    totalXp = friend.totalXp,
                    weeklyXp = SocialUtils.effectiveWeeklyXp(friend.weeklyXp, friend.weekKey, currentWeekKey),
                    currentStreak = friend.currentStreak.toInt().coerceAtLeast(0),
                    isCurrentUser = false
                )
            )
        }
        entries.sortedWith(
            compareByDescending<LeaderboardEntry> { it.weeklyXp }
                .thenByDescending { it.totalXp }
                .thenByDescending { it.level }
        )
    }

    val summaryByChatId = remember(chatSummaries) {
        chatSummaries.associateBy { it.chatId }
    }
    val normalizedQuery = searchQuery.trim().lowercase()
    val chatListItems = remember(acceptedFriends, summaryByChatId, socialState.uid, normalizedQuery) {
        acceptedFriends
            .map { friend ->
                val chatId = SocialConstants.buildChatId(socialState.uid, friend.friendUid)
                val summary = summaryByChatId[chatId]
                friend to summary
            }
            .filter { (friend, summary) ->
                if (normalizedQuery.isBlank()) true
                else {
                    friend.displayName.lowercase().contains(normalizedQuery) ||
                        friend.friendCode.lowercase().contains(normalizedQuery) ||
                        (summary?.lastMessageText?.lowercase()?.contains(normalizedQuery) == true)
                }
            }
            .sortedWith(
                compareByDescending<Pair<RemoteFriendEntry, RemoteChatSummary?>> { it.second?.updatedAtMillis ?: 0L }
                    .thenBy { it.first.displayName.lowercase() }
            )
    }
    val filteredFriends = remember(acceptedFriends, normalizedQuery) {
        if (normalizedQuery.isBlank()) acceptedFriends
        else acceptedFriends.filter {
            it.displayName.lowercase().contains(normalizedQuery) ||
                it.friendCode.lowercase().contains(normalizedQuery)
        }
    }
    val filteredLeaderboard = remember(leaderboard, normalizedQuery) {
        if (normalizedQuery.isBlank()) leaderboard
        else leaderboard.filter {
            it.displayName.lowercase().contains(normalizedQuery) ||
                it.friendCode.lowercase().contains(normalizedQuery)
        }
    }
    val filteredBills = remember(splitBills, normalizedQuery) {
        if (normalizedQuery.isBlank()) splitBills
        else splitBills.filter {
            it.title.lowercase().contains(normalizedQuery) ||
                it.creatorName.lowercase().contains(normalizedQuery) ||
                it.participantNames.values.any { name -> name.lowercase().contains(normalizedQuery) }
        }
    }

    Scaffold(
        snackbarHost = {
            if (!embeddedInTab) {
                FastSwipeableSnackbarHost(snackbarHostState)
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = if (embeddedInTab) {
            androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0)
        } else {
            androidx.compose.material3.ScaffoldDefaults.contentWindowInsets
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 8.dp,
                    bottom = if (embeddedInTab) 140.dp else 36.dp
                ),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Compact WhatsApp-style Header
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (!embeddedInTab) {
                            IconButton(
                                onClick = onBack,
                                modifier = Modifier.testTag("social_back_button")
                            ) {
                                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Kembali")
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Sosial",
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (socialState.isSignedIn && socialState.friendCode.isNotBlank()) {
                                val code = socialState.friendCode
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = code,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Surface(
                                        onClick = {
                                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                            clipboard.setPrimaryClip(ClipData.newPlainText("Kode Teman LifeLedger", code))
                                            onShowToast("Kode teman $code disalin!")
                                        },
                                        shape = RoundedCornerShape(999.dp),
                                        color = Color.Transparent,
                                        modifier = Modifier.testTag("social_copy_code_button")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.ContentCopy,
                                                contentDescription = "Salin Kode Teman",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(12.dp)
                                            )
                                            Text(
                                                text = "Salin",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            } else {
                                Text(
                                    text = "Chat, Status & Split Bill",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (socialState.isSignedIn) {
                            IconButton(
                                onClick = { openStoryTrigger++ },
                                modifier = Modifier.testTag("social_camera_status_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.CameraAlt,
                                    contentDescription = "Buat Status baru",
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            IconButton(
                                onClick = { showAddFriendDialog = true },
                                modifier = Modifier.testTag("social_open_add_friend_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.PersonAdd,
                                    contentDescription = "Tambah teman",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        IconButton(
                            onClick = { showPrivacyInfoDialog = true },
                            modifier = Modifier.testTag("social_privacy_info_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Shield,
                                contentDescription = "Info privasi data",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (socialState.isSignedIn) {
                            Box {
                                IconButton(
                                    onClick = { showOverflowMenu = true },
                                    modifier = Modifier.testTag("social_more_menu_button")
                                ) {
                                    if (socialState.isSyncing) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Outlined.MoreVert,
                                            contentDescription = "Menu lainnya",
                                            tint = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                                DropdownMenu(
                                    expanded = showOverflowMenu,
                                    onDismissRequest = { showOverflowMenu = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Sinkronkan Data") },
                                        leadingIcon = { Icon(Icons.Outlined.Refresh, contentDescription = null) },
                                        onClick = {
                                            showOverflowMenu = false
                                            onRefreshSocial()
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Ubah Nama (${socialState.displayName.ifBlank { "Kamu" }})") },
                                        leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
                                        onClick = {
                                            showOverflowMenu = false
                                            nameDraft = socialState.displayName
                                            showEditNameDialog = true
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Keluar Akun", color = MaterialTheme.colorScheme.error) },
                                        leadingIcon = {
                                            Icon(
                                                Icons.AutoMirrored.Outlined.Logout,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        },
                                        onClick = {
                                            showOverflowMenu = false
                                            signOutGoogleAccount(
                                                credentialManager = credentialManager,
                                                scope = scope,
                                                onComplete = onSignedOut
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                    // Notification permission reminder card (Android 13+)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotifPermission) {
                    item {
                        Surface(
                            shape = MaterialTheme.shapes.large,
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.NotificationsActive,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "Aktifkan notifikasi agar tidak ketinggalan chat baru & permintaan teman.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(
                                    onClick = { notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                                    modifier = Modifier.testTag("social_enable_notif_button")
                                ) {
                                    Text("Aktifkan")
                                }
                            }
                        }
                    }
                }

                if (!socialState.isSignedIn) {
                    // Guest / Offline mode card
                    item {
                        LedgerCard(
                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                            borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                horizontalAlignment = Alignment.Start
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Group,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimary
                                        )
                                    }
                                    Column {
                                        Text(
                                            text = "Mode Tamu Offline Aktif",
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                        )
                                        Text(
                                            text = "Opsional — tidak wajib login untuk mencatat harian",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                Text(
                                    text = "Masuk dengan akun Google untuk mendapatkan Kode Teman unik (LL-XXXXXX), menambahkan teman, dan bersaing sehat di Leaderboard XP mingguan.",
                                    style = MaterialTheme.typography.bodySmall
                                )

                                socialState.errorMessage?.let { err ->
                                    Text(
                                        text = err,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }

                                Button(
                                    onClick = {
                                        isSigningIn = true
                                        onGoogleSignInClicked(
                                            context = context,
                                            credentialManager = credentialManager,
                                            scope = scope,
                                            onAuthSuccess = {
                                                isSigningIn = false
                                                onAuthSucceeded()
                                            },
                                            onAuthError = { msg ->
                                                isSigningIn = false
                                                onShowToast(msg)
                                            },
                                            onAuthCancelled = {
                                                isSigningIn = false
                                            }
                                        )
                                    },
                                    enabled = !isSigningIn,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("social_google_signin_button")
                                ) {
                                    if (isSigningIn) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            strokeWidth = 2.dp
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text("Menghubungkan...")
                                    } else {
                                        Text("Masuk dengan Google")
                                    }
                                }

                                Text(
                                    text = "Catatan: Login menggunakan Google Sign-In yang sudah terhubung dengan Firebase proyek ini.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    // Capsule Search Bar ("Cari teman atau chat...")
                    item {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            tonalElevation = 0.dp,
                            shadowElevation = 0.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 14.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Search,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(vertical = 10.dp),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    if (searchQuery.isEmpty()) {
                                        Text(
                                            text = "Cari teman atau chat...",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                                        )
                                    }
                                    BasicTextField(
                                        value = searchQuery,
                                        onValueChange = { searchQuery = it.take(80) },
                                        singleLine = true,
                                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                                            color = MaterialTheme.colorScheme.onSurface
                                        ),
                                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("social_search_input")
                                    )
                                }
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(
                                        onClick = { searchQuery = "" },
                                        modifier = Modifier.testTag("social_search_clear_btn")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Close,
                                            contentDescription = "Hapus pencarian",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Horizontal Filter Chips: Semua | Teman | XP | Bill
                    item {
                        val pendingCount = socialState.incomingRequests.size
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(horizontal = 2.dp)
                        ) {
                            item {
                                FilterChip(
                                    selected = selectedTab == 0,
                                    onClick = { selectTab(0) },
                                    label = { Text("Semua", maxLines = 1) },
                                    shape = RoundedCornerShape(999.dp),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    ),
                                    modifier = Modifier.testTag("social_chip_all")
                                )
                            }
                            item {
                                FilterChip(
                                    selected = selectedTab == 1,
                                    onClick = { selectTab(1) },
                                    label = {
                                        val label = if (pendingCount > 0) "Teman ($pendingCount)" else "Teman"
                                        Text(label, maxLines = 1)
                                    },
                                    shape = RoundedCornerShape(999.dp),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    ),
                                    modifier = Modifier.testTag("social_tab_friends")
                                )
                            }
                            item {
                                FilterChip(
                                    selected = selectedTab == 3,
                                    onClick = { selectTab(3) },
                                    label = { Text("XP", maxLines = 1) },
                                    shape = RoundedCornerShape(999.dp),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    ),
                                    modifier = Modifier.testTag("social_tab_leaderboard")
                                )
                            }
                            item {
                                FilterChip(
                                    selected = selectedTab == 2,
                                    onClick = { selectTab(2) },
                                    label = {
                                        Text(
                                            if (splitBills.isNotEmpty()) "Bill (${splitBills.size})" else "Bill",
                                            maxLines = 1
                                        )
                                    },
                                    shape = RoundedCornerShape(999.dp),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    ),
                                    modifier = Modifier.testTag("social_tab_split_bills")
                                )
                            }
                        }
                    }

                    when (selectedTab) {
                        // TAB 0: Semua (Status/Story + WhatsApp-style Chat List)
                        0 -> {
                            item {
                                DailyMomentsSection(
                                    currentUid = socialState.uid,
                                    moments = dailyMoments,
                                    acceptedFriendUids = socialState.acceptedRequestUids,
                                    isUploading = isUploadingMoment,
                                    uploadProgress = momentUploadProgress,
                                    onPostMoment = onPostDailyMoment,
                                    onOpenShareMomentForStatus = onOpenShareMomentForStatus,
                                    onToggleReaction = onToggleMomentReaction,
                                    onReplyToStory = onReplyToDailyMoment,
                                    onMarkMomentViewed = onMarkMomentViewed,
                                    onDeleteMoment = onDeleteDailyMoment,
                                    onShowToast = onShowToast,
                                    openCreateTrigger = openStoryTrigger
                                )
                            }

                            if (socialState.incomingRequests.isNotEmpty()) {
                                item {
                                    Surface(
                                        onClick = { selectTab(1) },
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("social_pending_req_banner")
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 14.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.PersonAdd,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Text(
                                                text = "${socialState.incomingRequests.size} permintaan teman menunggu persetujuan",
                                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Text(
                                                text = "Lihat",
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }

                            if (chatListItems.isEmpty()) {
                                item {
                                    EmptyStateCard(
                                        icon = Icons.Outlined.ChatBubbleOutline,
                                        title = if (normalizedQuery.isNotBlank()) "Chat tidak ditemukan"
                                        else "Belum ada obrolan aktif",
                                        subtitle = if (normalizedQuery.isNotBlank()) "Coba kata kunci lain atau tambah teman baru."
                                        else "Ketuk ikon tambah teman di kanan atas untuk mulai chat & patungan Split Bill."
                                    )
                                }
                            } else {
                                itemsIndexed(
                                    items = chatListItems,
                                    key = { _, pair -> "chat_row_${pair.first.friendUid}" }
                                ) { idx, (friend, summary) ->
                                    WhatsAppChatRow(
                                        friend = friend,
                                        summary = summary,
                                        currentUid = socialState.uid,
                                        onClick = { onOpenChatWithFriend(friend) }
                                    )
                                    if (idx < chatListItems.lastIndex) {
                                        HorizontalDivider(
                                            modifier = Modifier.padding(start = 66.dp),
                                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                                        )
                                    }
                                }
                            }
                        }

                        // TAB 1: Teman (Requests & Friends)
                        1 -> {
                            if (socialState.incomingRequests.isNotEmpty()) {
                                item {
                                    Text(
                                        text = "Permintaan Masuk (${socialState.incomingRequests.size})",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                items(
                                    items = socialState.incomingRequests,
                                    key = { "req_in_${it.requestId}" }
                                ) { req ->
                                    IncomingFriendRequestCard(
                                        request = req,
                                        onAccept = { onAcceptFriendRequest(req) },
                                        onReject = { onRejectFriendRequest(req) }
                                    )
                                }
                            }

                            if (socialState.sentRequests.isNotEmpty()) {
                                item {
                                    Text(
                                        text = "Permintaan Terkirim (${socialState.sentRequests.size})",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                items(
                                    items = socialState.sentRequests,
                                    key = { "req_out_${it.requestId}" }
                                ) { req ->
                                    SentFriendRequestCard(
                                        request = req,
                                        onCancel = { onCancelFriendRequest(req) }
                                    )
                                }
                            }

                            item {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Teman Diterima (${filteredFriends.size})",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                    )
                                    TextButton(onClick = { showAddFriendDialog = true }) {
                                        Icon(Icons.Outlined.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Tambah")
                                    }
                                }
                            }

                            if (filteredFriends.isEmpty()) {
                                item {
                                    EmptyStateCard(
                                        icon = Icons.Outlined.Group,
                                        title = "Belum ada teman terhubung dua arah",
                                        subtitle = "Bagikan kode ${socialState.friendCode} atau ketuk Tambah untuk kirim permintaan teman."
                                    )
                                }
                            } else {
                                items(
                                    items = filteredFriends,
                                    key = { "friend_${it.friendUid}" }
                                ) { friend ->
                                    FriendListItemCard(
                                        friend = friend,
                                        currentWeekKey = currentWeekKey,
                                        onChatClick = { onOpenChatWithFriend(friend) },
                                        onRemoveClick = { pendingDeleteFriend = friend }
                                    )
                                }
                            }

                            if (legacyUnverifiedFriends.isNotEmpty()) {
                                item {
                                    Text(
                                        text = "Perlu Konfirmasi Ulang (${legacyUnverifiedFriends.size})",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                items(
                                    items = legacyUnverifiedFriends,
                                    key = { "legacy_${it.friendUid}" }
                                ) { friend ->
                                    Surface(
                                        shape = MaterialTheme.shapes.large,
                                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = friend.displayName.ifBlank { friend.friendCode },
                                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                                                )
                                                Text(
                                                    text = "${friend.friendCode} • Perlu persetujuan 2 arah agar chat aktif",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            FilledTonalButton(
                                                onClick = { onSendFriendRequest(friend.friendCode) {} }
                                            ) {
                                                Text("Minta")
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // TAB 3: XP Leaderboard
                        3 -> {
                            item {
                                Text(
                                    text = "Peringkat XP Mingguan • $currentWeekKey",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            itemsIndexed(
                                items = filteredLeaderboard,
                                key = { _, item -> "lb_${item.uid}" }
                            ) { index, entry ->
                                LeaderboardRowCard(rank = index + 1, entry = entry)
                            }
                        }

                        // TAB 2: Split Bill
                        else -> {
                            item {
                                Button(
                                    onClick = { showCreateSplitBill = true },
                                    enabled = acceptedFriends.isNotEmpty(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("social_create_split_bill_btn")
                                ) {
                                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Buat Split Bill")
                                }
                            }
                            if (filteredBills.isEmpty()) {
                                item {
                                    EmptyStateCard(
                                        icon = Icons.Outlined.ReceiptLong,
                                        title = "Belum ada Split Bill",
                                        subtitle = "Buat patungan dengan teman yang sudah terhubung. Piutang lokal otomatis tercatat & bisa dibagikan ke WhatsApp."
                                    )
                                }
                            } else {
                                items(
                                    items = filteredBills,
                                    key = { "bill_${it.billId}" }
                                ) { bill ->
                                    SplitBillCard(
                                        bill = bill,
                                        currentUid = socialState.uid,
                                        accounts = state.finance.accounts,
                                        onMarkWaitingPaid = { onMarkSplitBillWaitingPaid(bill) },
                                        onConfirmParticipantPaid = { pUid, accId ->
                                            onConfirmSplitBillPaid(bill, pUid, accId)
                                        },
                                        onShareWhatsApp = {
                                            shareSplitBillViaWhatsApp(context, bill) { msg -> onShowToast(msg) }
                                        },
                                        onDeleteBill = { onDeleteSplitBill(bill) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPrivacyInfoDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyInfoDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Outlined.Shield,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = { Text("Privasi Data Terjaga") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Saldo, transaksi, hutang/piutang, investasi & omzet Bisnis Pulsa tetap 100% lokal di perangkatmu.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = "Hanya nama tampilan, Kode Teman, level, XP, streak, serta konten sosial (chat, Split Bill & Momen Harian) yang disinkronkan.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (socialState.isSignedIn && socialState.lastSyncedAtMillis > 0L) {
                        Text(
                            text = "Sinkronisasi terakhir: ${formatTimeOnly(socialState.lastSyncedAtMillis)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { showPrivacyInfoDialog = false },
                    modifier = Modifier.testTag("social_privacy_info_ok_button")
                ) {
                    Text("Mengerti")
                }
            }
        )
    }

    if (showEditNameDialog) {
        AlertDialog(
            onDismissRequest = { showEditNameDialog = false },
            title = { Text("Ubah Nama Tampilan") },
            text = {
                OutlinedTextField(
                    value = nameDraft,
                    onValueChange = { nameDraft = it.take(60) },
                    label = { Text("Nama di Leaderboard") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateDisplayName(nameDraft)
                        showEditNameDialog = false
                    },
                    enabled = nameDraft.trim().isNotEmpty()
                ) { Text("Simpan") }
            },
            dismissButton = {
                TextButton(onClick = { showEditNameDialog = false }) { Text("Batal") }
            }
        )
    }

    pendingDeleteFriend?.let { friend ->
        AlertDialog(
            onDismissRequest = { pendingDeleteFriend = null },
            title = { Text("Hapus Teman?") },
            text = { Text("Hapus ${friend.displayName} (${friend.friendCode}) dari daftar teman dan leaderboard?") },
            confirmButton = {
                Button(
                    onClick = {
                        onRemoveFriend(friend.friendUid)
                        pendingDeleteFriend = null
                    }
                ) { Text("Hapus") }
            },
            dismissButton = {
                OutlinedButton(onClick = { pendingDeleteFriend = null }) { Text("Batal") }
            }
        )
    }

    if (showAddFriendDialog && socialState.isSignedIn) {
        AlertDialog(
            onDismissRequest = { showAddFriendDialog = false },
            title = { Text("Tambah Teman") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Cari lewat kode teman, username, atau email. Chat aktif setelah disetujui kedua pihak.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = friendQueryInput,
                        onValueChange = { friendQueryInput = it.take(120) },
                        label = {
                            Text(
                                text = "Kode / Username / Email",
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        placeholder = { Text("LL-XXXXXX / nama") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("social_friend_code_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSendFriendRequest(friendQueryInput.trim()) {
                            friendQueryInput = ""
                            showAddFriendDialog = false
                            selectTab(1)
                        }
                    },
                    enabled = !socialState.isAddingFriend && friendQueryInput.trim().length >= 2,
                    modifier = Modifier.testTag("social_add_friend_button")
                ) {
                    if (socialState.isAddingFriend) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text("Kirim")
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddFriendDialog = false }) { Text("Batal") }
            }
        )
    }

    if (showCreateSplitBill && socialState.isSignedIn) {
        CreateSplitBillDialog(
            currentUid = socialState.uid,
            currentDisplayName = socialState.displayName.ifBlank { "Kamu" },
            friends = acceptedFriends,
            onSubmit = { title, subtotal, tax, method, participants ->
                onCreateSplitBill(title, subtotal, tax, method, participants) {
                    showCreateSplitBill = false
                    selectTab(2)
                }
            },
            onDismiss = { showCreateSplitBill = false }
        )
    }
}

@Composable
private fun WhatsAppChatRow(
    friend: RemoteFriendEntry,
    summary: RemoteChatSummary?,
    currentUid: String,
    onClick: () -> Unit
) {
    val hasChat = summary != null && summary.updatedAtMillis > 0L
    val isLastSentByMe = hasChat && summary?.lastSenderUid == currentUid
    val myLastReadAt = summary?.lastReadAtByUser?.get(currentUid) ?: 0L
    val friendLastReadAt = summary?.lastReadAtByUser?.get(friend.friendUid) ?: 0L
    val isUnread = hasChat && !isLastSentByMe && (summary?.updatedAtMillis ?: 0L) > myLastReadAt
    val isReadByFriend = isLastSentByMe && (summary?.updatedAtMillis ?: 0L) <= friendLastReadAt

    val previewText = when {
        !hasChat -> "Ketuk untuk mulai mengobrol"
        summary?.lastMessageType == SocialConstants.MSG_STICKER -> {
            if (com.example.data.social.CustomStickerStore.isCustomStickerText(summary.lastMessageText)) {
                "Stiker Kustom"
            } else {
                val s = ChatStickerPack.findById(summary.lastMessageText)
                if (s != null) "${s.emoji} ${s.label}" else "Stiker"
            }
        }
        summary?.lastMessageType == SocialConstants.MSG_IMAGE -> summary.lastMessageText.ifBlank { "Foto" }
        summary?.lastMessageType == SocialConstants.MSG_VOICE -> "Voice Note"
        summary?.lastMessageType == SocialConstants.MSG_MOOD -> "Mood hari ini"
        summary?.lastMessageType == SocialConstants.MSG_SPLIT_BILL -> "Split Bill: ${summary.lastMessageText}"
        summary?.lastMessageType == SocialConstants.MSG_TRANSFER -> summary.lastMessageText.ifBlank { "Transfer Saldo" }
        summary?.lastMessageType == SocialConstants.MSG_APP_CARD -> "Momen: ${summary.lastMessageText.ifBlank { "Kartu Momen" }}"
        else -> summary?.lastMessageText?.ifBlank { "Pesan baru" } ?: ""
    }

    val timeLabel = if (hasChat) formatChatRowTime(summary!!.updatedAtMillis) else ""

    Surface(
        onClick = onClick,
        color = Color.Transparent,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("chat_list_row_${friend.friendUid}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = (friend.displayName.firstOrNull() ?: 'T').uppercase(),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = friend.displayName.ifBlank { friend.friendCode },
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (timeLabel.isNotBlank()) {
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = timeLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (isUnread) FontWeight.Bold else FontWeight.Normal
                            ),
                            color = if (isUnread) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (isLastSentByMe) {
                        Icon(
                            imageVector = if (isReadByFriend) Icons.Outlined.DoneAll else Icons.Outlined.Done,
                            contentDescription = if (isReadByFriend) "Dibaca" else "Terkirim",
                            tint = if (isReadByFriend) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Text(
                        text = previewText,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontWeight = if (isUnread) FontWeight.SemiBold else FontWeight.Normal
                        ),
                        color = if (isUnread) MaterialTheme.colorScheme.onSurface
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (isUnread) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                        )
                    }
                }
            }
        }
    }
}

private fun formatChatRowTime(millis: Long): String {
    val now = Calendar.getInstance()
    val target = Calendar.getInstance().apply { timeInMillis = millis }
    return when {
        now.get(Calendar.YEAR) == target.get(Calendar.YEAR) &&
            now.get(Calendar.DAY_OF_YEAR) == target.get(Calendar.DAY_OF_YEAR) -> formatTimeOnly(millis)
        now.get(Calendar.YEAR) == target.get(Calendar.YEAR) &&
            now.get(Calendar.DAY_OF_YEAR) - target.get(Calendar.DAY_OF_YEAR) == 1 -> "Kemarin"
        else -> SimpleDateFormat("dd/MM/yy", Locale.forLanguageTag("id-ID")).format(Date(millis))
    }
}

@Composable
private fun IncomingFriendRequestCard(
    request: RemoteFriendRequest,
    onAccept: () -> Unit,
    onReject: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("friend_request_in_${request.requestId}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = (request.fromName.firstOrNull() ?: 'T').uppercase(),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = request.fromName.ifBlank { request.fromFriendCode },
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${request.fromFriendCode} • Ingin berteman denganmu",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onReject,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("friend_reject_${request.requestId}")
                ) {
                    Icon(Icons.Outlined.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Tolak")
                }
                Button(
                    onClick = onAccept,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("friend_accept_${request.requestId}")
                ) {
                    Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Terima")
                }
            }
        }
    }
}

@Composable
private fun SentFriendRequestCard(
    request: RemoteFriendRequest,
    onCancel: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("friend_request_out_${request.requestId}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = request.toName.ifBlank { request.toFriendCode },
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = request.toFriendCode,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    StatusPill(
                        text = "Menunggu",
                        textColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer
                    )
                }
            }
            TextButton(
                onClick = onCancel,
                modifier = Modifier.testTag("friend_cancel_${request.requestId}")
            ) {
                Text("Batalkan", color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun LeaderboardRowCard(rank: Int, entry: LeaderboardEntry) {
    val rankColor = when (rank) {
        1 -> Color(0xFFD4A024)
        2 -> Color(0xFF8A99A8)
        3 -> Color(0xFFB57245)
        else -> MaterialTheme.colorScheme.surfaceContainerHighest
    }
    val rankTextColor = if (rank <= 3) Color.White else MaterialTheme.colorScheme.onSurfaceVariant

    Surface(
        shape = MaterialTheme.shapes.large,
        color = if (entry.isCurrentUser) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        border = if (entry.isCurrentUser) {
            BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
        } else {
            null
        },
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(rankColor),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "#$rank",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                    color = rankTextColor
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (entry.isCurrentUser) "${entry.displayName} (Kamu)" else entry.displayName,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "LV ${entry.level}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        Icon(
                            imageVector = Icons.Outlined.LocalFireDepartment,
                            contentDescription = null,
                            tint = Color(0xFFD85A26),
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "${entry.currentStreak}h",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = entry.friendCode,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Star,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "${entry.weeklyXp} XP",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun FriendListItemCard(
    friend: RemoteFriendEntry,
    currentWeekKey: String,
    onChatClick: () -> Unit,
    onRemoveClick: () -> Unit
) {
    val weekXp = SocialUtils.effectiveWeeklyXp(friend.weeklyXp, friend.weekKey, currentWeekKey)
    Surface(
        onClick = onChatClick,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("friend_card_${friend.friendUid}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.secondaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = (friend.displayName.firstOrNull() ?: 'T').uppercase(),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = friend.displayName.ifBlank { friend.friendCode },
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${friend.friendCode} • LV ${friend.level} • Streak ${friend.currentStreak}h • $weekXp XP mgg",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onChatClick) {
                Icon(
                    imageVector = Icons.Outlined.ChatBubbleOutline,
                    contentDescription = "Chat dengan ${friend.displayName}",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            IconButton(onClick = onRemoveClick) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = "Hapus teman ${friend.displayName}",
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}
